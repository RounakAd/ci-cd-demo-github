package com.example.taskflow.api;

import com.example.taskflow.api.dto.ApiError;
import com.example.taskflow.exception.InvalidTaskStateException;
import com.example.taskflow.exception.TaskNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Comparator;
import java.util.List;

/**
 * Translates exceptions into HTTP responses — one single place instead of {@code try/catch}
 * in every controller method.
 *
 * <p>{@code @RestControllerAdvice} applies to all controllers; each {@code @ExceptionHandler}
 * method declares which exception it owns. Spring picks the <b>most specific</b> match, so
 * adding a handler for a subclass never breaks the parent handler.</p>
 *
 * <p>The mapping used here is a small but important design decision, and it is worth learning
 * because interviewers ask about it:</p>
 * <table border="1">
 *   <caption>Exception to status mapping</caption>
 *   <tr><th>Exception</th><th>Status</th><th>Meaning</th></tr>
 *   <tr><td>{@link TaskNotFoundException}</td><td>404</td><td>the resource does not exist</td></tr>
 *   <tr><td>{@link InvalidTaskStateException}</td><td>409</td><td>valid request, illegal state</td></tr>
 *   <tr><td>{@link MethodArgumentNotValidException}</td><td>400</td><td>body failed bean validation</td></tr>
 *   <tr><td>{@link ConstraintViolationException}</td><td>400</td><td>query/path parameter out of range</td></tr>
 *   <tr><td>{@link HttpMessageNotReadableException}</td><td>400</td><td>malformed or unparsable JSON</td></tr>
 *   <tr><td>{@link MethodArgumentTypeMismatchException}</td><td>400</td><td>wrong type, e.g. {@code /tasks/abc}</td></tr>
 *   <tr><td>{@link NoResourceFoundException}</td><td>404</td><td>unknown URL (not a 500!)</td></tr>
 *   <tr><td>{@link HttpRequestMethodNotSupportedException}</td><td>405</td><td>wrong HTTP verb for that URL</td></tr>
 *   <tr><td>{@link HttpMediaTypeNotSupportedException}</td><td>415</td><td>body is not JSON</td></tr>
 *   <tr><td>{@link Exception}</td><td>500</td><td>anything unexpected — never leak a stack trace</td></tr>
 * </table>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 404 — the id in the URL does not exist.
     */
    @ExceptionHandler(TaskNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(TaskNotFoundException ex, HttpServletRequest request) {
        ApiError body = ApiError.of(
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    /**
     * 409 — the requested status transition is not part of the state machine.
     * The allowed target statuses are appended so the client can correct itself.
     */
    @ExceptionHandler(InvalidTaskStateException.class)
    public ResponseEntity<ApiError> handleInvalidState(InvalidTaskStateException ex, HttpServletRequest request) {
        ApiError body = ApiError.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI(),
                List.of("allowed: " + ex.getAllowed()));
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    /**
     * 400 — the JSON body was parsed but violated {@code @NotBlank}, {@code @Size}, ... .
     * Every violated field becomes one entry in {@code details}, sorted by field name so the
     * response is deterministic (nice for snapshot tests).
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        List<String> details = ex.getBindingResult().getFieldErrors().stream()
                .sorted(Comparator.comparing(FieldError::getField))
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .toList();

        ApiError body = ApiError.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                "Validation failed for " + details.size() + " field(s)",
                request.getRequestURI(),
                details);
        return ResponseEntity.badRequest().body(body);
    }

    /**
     * 400 — a method-level constraint failed, e.g. {@code ?size=500} (max 100)
     * or {@code ?page=-1} (min 0).
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> handleConstraintViolation(ConstraintViolationException ex,
                                                             HttpServletRequest request) {
        List<String> details = ex.getConstraintViolations().stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .sorted()
                .toList();

        ApiError body = ApiError.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                "Invalid request parameter(s)",
                request.getRequestURI(),
                details);
        return ResponseEntity.badRequest().body(body);
    }

    /**
     * 400 — the body is not valid JSON, or contains a value that cannot be converted
     * (for example {@code "priority": "URGENT"} — not a known enum constant).
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException ex,
                                                         HttpServletRequest request) {
        ApiError body = ApiError.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                "Malformed request body. Expected valid JSON with known enum values.",
                request.getRequestURI());
        return ResponseEntity.badRequest().body(body);
    }

    /**
     * 400 — a path variable or query parameter has the wrong type,
     * e.g. {@code GET /api/v1/tasks/abc} where a number is required.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
                                                       HttpServletRequest request) {
        ApiError body = ApiError.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                "Invalid value '" + ex.getValue() + "' for parameter '" + ex.getName() + "'",
                request.getRequestURI());
        return ResponseEntity.badRequest().body(body);
    }

    /**
     * 404 — the URL does not match any controller <b>and</b> no static file.
     *
     * <p>This handler exists because of a subtle trap: without it, the generic
     * {@link #handleUnexpected} below would turn a simple typo in the URL into a 500,
     * which is both wrong and alarming for monitoring. Spring 6.1 throws
     * {@code NoResourceFoundException} from the static resource handler when nothing
     * matches, so it must be mapped explicitly.</p>
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNoResource(NoResourceFoundException ex,
                                                     HttpServletRequest request) {
        ApiError body = ApiError.of(
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                "No endpoint " + request.getMethod() + " " + request.getRequestURI(),
                request.getRequestURI());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    /**
     * 405 — the URL exists but not for this HTTP method,
     * e.g. {@code PATCH /api/v1/tasks} (the collection has no PATCH).
     *
     * <p>The {@code Allow} header is added so a client can discover what is supported.</p>
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex,
                                                             HttpServletRequest request) {
        ApiError body = ApiError.of(
                HttpStatus.METHOD_NOT_ALLOWED.value(),
                HttpStatus.METHOD_NOT_ALLOWED.getReasonPhrase(),
                "Method " + ex.getMethod() + " is not supported for " + request.getRequestURI(),
                request.getRequestURI(),
                ex.getSupportedHttpMethods() == null
                        ? List.of()
                        : List.of("allowed: " + ex.getSupportedHttpMethods()));
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(ex.getHeaders())
                .body(body);
    }

    /**
     * 415 — the request body has a content type this endpoint cannot consume,
     * e.g. {@code POST /api/v1/tasks} with {@code text/plain}.
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiError> handleUnsupportedMediaType(HttpMediaTypeNotSupportedException ex,
                                                               HttpServletRequest request) {
        ApiError body = ApiError.of(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE.value(),
                HttpStatus.UNSUPPORTED_MEDIA_TYPE.getReasonPhrase(),
                "Content type '" + ex.getContentType() + "' is not supported. Use application/json.",
                request.getRequestURI());
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(body);
    }

    /**
     * 500 — last line of defence.
     *
     * <p>The stack trace is logged (so operators can debug) but never returned, because stack
     * traces leak internal class names, library versions and sometimes secrets. This is a
     * genuine security control, not just tidiness.</p>
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception while processing {}", request.getRequestURI(), ex);
        ApiError body = ApiError.of(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase(),
                "Unexpected server error. Please retry or contact support.",
                request.getRequestURI());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
    }
}
