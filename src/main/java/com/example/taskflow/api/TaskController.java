package com.example.taskflow.api;

import com.example.taskflow.api.dto.PageResponse;
import com.example.taskflow.api.dto.TaskCreateRequest;
import com.example.taskflow.api.dto.TaskResponse;
import com.example.taskflow.api.dto.TaskStatsResponse;
import com.example.taskflow.api.dto.TaskStatusUpdateRequest;
import com.example.taskflow.api.dto.TaskUpdateRequest;
import com.example.taskflow.domain.Task;
import com.example.taskflow.domain.TaskPriority;
import com.example.taskflow.domain.TaskStatus;
import com.example.taskflow.service.PageResult;
import com.example.taskflow.service.TaskService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * REST endpoints for tasks — the HTTP adapter around {@link TaskService}.
 *
 * <p>Design rules followed here:</p>
 * <ul>
 *   <li><b>Thin controller.</b> No business logic, only HTTP concerns: status codes, headers,
 *       DTO mapping. This is why the controller tests can mock the service.</li>
 *   <li><b>Correct status codes.</b> 200 for reads/updates, 201 + {@code Location} for
 *       creation, 204 for deletion, 400/404/409 for the three failure families.</li>
 *   <li><b>Versioned path.</b> {@code /api/v1/...} so a future v2 can live side by side.</li>
 * </ul>
 *
 * <p>{@code @Validated} at class level activates method-level validation, which is what makes
 * the {@code @Min}/{@code @Max} annotations on the query parameters effective.</p>
 */
@RestController
@RequestMapping("/api/v1/tasks")
@Validated
public class TaskController {

    private final TaskService service;
    private final Clock clock;

    public TaskController(TaskService service, Clock clock) {
        this.service = service;
        this.clock = clock;
    }

    /**
     * <b>GET /api/v1/tasks</b> — list tasks with optional filtering and pagination.
     *
     * @param status   optional status filter, e.g. {@code ?status=IN_PROGRESS}
     * @param priority optional priority filter, e.g. {@code ?priority=HIGH}
     * @param q        optional case-insensitive keyword matched against title and description
     * @param page     zero-based page index (default 0)
     * @param size     page size, 1..100 (default 10) — capped to protect the server
     * @return a paginated envelope
     */
    @GetMapping
    public PageResponse<TaskResponse> list(
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "page must be >= 0") int page,
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "size must be >= 1")
            @Max(value = 100, message = "size must be <= 100") int size) {

        PageResult<Task> result = service.search(status, priority, query, page, size);
        LocalDate today = LocalDate.now(clock);
        List<TaskResponse> content = result.content().stream()
                .map(task -> TaskResponse.from(task, today))
                .toList();
        return PageResponse.of(result, content);
    }

    /**
     * <b>GET /api/v1/tasks/{id}</b> — fetch one task.
     *
     * @return 200 with the task, or 404 when it does not exist
     */
    @GetMapping("/{id}")
    public TaskResponse getById(@PathVariable Long id) {
        return toResponse(service.get(id));
    }

    /**
     * <b>POST /api/v1/tasks</b> — create a task.
     *
     * <p>Returns {@code 201 Created} and a {@code Location: /api/v1/tasks/{id}} header, which
     * is what a well-behaved REST client expects after a successful create.</p>
     *
     * @param request validated body
     * @return 201 with the created task
     */
    @PostMapping
    public ResponseEntity<TaskResponse> create(@Valid @RequestBody TaskCreateRequest request) {
        Task created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(toResponse(created));
    }

    /**
     * <b>PUT /api/v1/tasks/{id}</b> — replace the editable fields of a task.
     *
     * @return 200 with the updated task, 404 when it does not exist
     */
    @PutMapping("/{id}")
    public TaskResponse replace(@PathVariable Long id, @Valid @RequestBody TaskUpdateRequest request) {
        return toResponse(service.replace(id, request));
    }

    /**
     * <b>PATCH /api/v1/tasks/{id}/status</b> — move a task through its lifecycle.
     *
     * <p>PATCH is the right verb here because we change exactly one field. An illegal
     * transition yields 409 Conflict, not 400: the request is syntactically fine.</p>
     *
     * @return 200 with the updated task, 404 when missing, 409 when the transition is illegal
     */
    @PatchMapping("/{id}/status")
    public TaskResponse changeStatus(@PathVariable Long id, @Valid @RequestBody TaskStatusUpdateRequest request) {
        return toResponse(service.changeStatus(id, request));
    }

    /**
     * <b>DELETE /api/v1/tasks/{id}</b> — remove a task.
     *
     * <p>Returns 204 No Content on success: there is nothing meaningful to send back, and a
     * body would force clients to ignore it.</p>
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    /**
     * <b>GET /api/v1/tasks/stats</b> — dashboard aggregates.
     *
     * <p>Note the ordering trap: {@code /stats} is a literal segment and Spring's
     * {@code PathPattern} comparator ranks literals above the {@code {id}} variable, so this
     * mapping wins over {@code GET /{id}} without any extra configuration.</p>
     */
    @GetMapping("/stats")
    public TaskStatsResponse stats() {
        return service.stats();
    }

    /**
     * Maps a domain object to the response DTO using "today" from the injected clock, so
     * overdue flags are computed consistently in tests and at runtime.
     */
    private TaskResponse toResponse(Task task) {
        return TaskResponse.from(task, LocalDate.now(clock));
    }
}
