package com.example.taskflow.api.dto;

import java.time.Instant;
import java.util.List;

/**
 * Standard error payload returned by every failing request.
 *
 * <p>One shape for all errors is a small thing that makes a big difference: a client (or the
 * UI in this repo) can implement error handling once. Compare that to Spring Boot's default
 * error body, which changes shape depending on what went wrong.</p>
 *
 * @param timestamp when the error happened (UTC)
 * @param status    HTTP status code
 * @param error     HTTP reason phrase, e.g. {@code Not Found}
 * @param message   human readable summary, safe to show to a user
 * @param path      request URI that failed
 * @param details   field-level messages for validation errors; empty for other errors
 */
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        List<String> details
) {

    /**
     * Factory for errors without field-level details.
     */
    public static ApiError of(int status, String error, String message, String path) {
        return new ApiError(Instant.now(), status, error, message, path, List.of());
    }

    /**
     * Factory for validation errors, which carry one message per violated constraint.
     */
    public static ApiError of(int status, String error, String message, String path, List<String> details) {
        return new ApiError(Instant.now(), status, error, message, path, details == null ? List.of() : details);
    }
}
