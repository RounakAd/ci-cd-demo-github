package com.example.taskflow.service;

import com.example.taskflow.api.dto.TaskCreateRequest;
import com.example.taskflow.api.dto.TaskResponse;
import com.example.taskflow.api.dto.TaskStatsResponse;
import com.example.taskflow.api.dto.TaskStatusUpdateRequest;
import com.example.taskflow.api.dto.TaskUpdateRequest;
import com.example.taskflow.domain.Task;
import com.example.taskflow.domain.TaskPriority;
import com.example.taskflow.domain.TaskStatus;
import com.example.taskflow.exception.InvalidTaskStateException;
import com.example.taskflow.exception.TaskNotFoundException;
import com.example.taskflow.repository.TaskRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Business logic for tasks.
 *
 * <p>This is the only place where rules live:</p>
 * <ul>
 *   <li>defaults (status {@code TODO}, priority {@code MEDIUM});</li>
 *   <li>normalisation (trim, blank becomes {@code null});</li>
 *   <li>the status state machine;</li>
 *   <li>filtering, sorting and pagination;</li>
 *   <li>the statistics calculation.</li>
 * </ul>
 *
 * <p>The controller stays a thin HTTP adapter and the repository stays a dumb store, which
 * makes both trivially testable and this class the only thing with real logic.</p>
 *
 * <p><b>Clock injection:</b> {@link Clock} is a bean (see
 * {@link com.example.taskflow.config.ApplicationConfig}). Injecting it instead of calling
 * {@code Instant.now()} directly is what makes time-dependent behaviour (timestamps, overdue
 * detection) testable without sleeping or mocking static methods.</p>
 */
@Service
public class TaskService {

    private final TaskRepository repository;
    private final Clock clock;

    /**
     * Constructor injection: the dependencies are final, the object is always fully
     * initialised, and unit tests can pass in fakes without any Spring context.
     */
    public TaskService(TaskRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    // ------------------------------------------------------------------
    // Read operations
    // ------------------------------------------------------------------

    /**
     * Filters, sorts and paginates tasks.
     *
     * <p>All three filters are optional and combine with AND. The keyword is matched
     * case-insensitively against the title and the description.</p>
     *
     * @param status   optional status filter
     * @param priority optional priority filter
     * @param query    optional keyword, {@code null}/blank means "no keyword filter"
     * @param page     zero-based page index
     * @param size     page size
     * @return one page of matching tasks
     */
    public PageResult<Task> search(TaskStatus status, TaskPriority priority, String query, int page, int size) {
        String needle = query == null ? null : query.trim().toLowerCase(Locale.ROOT);

        List<Task> matches = repository.findAll().stream()
                .filter(task -> status == null || task.status() == status)
                .filter(task -> priority == null || task.priority() == priority)
                .filter(task -> matchesKeyword(task, needle))
                .toList();

        return PageResult.of(matches, page, size);
    }

    /**
     * @param id task id
     * @return the task
     * @throws TaskNotFoundException when the id does not exist
     */
    public Task get(Long id) {
        return repository.findById(id).orElseThrow(() -> new TaskNotFoundException(id));
    }

    // ------------------------------------------------------------------
    // Write operations
    // ------------------------------------------------------------------

    /**
     * Creates a task from a validated request.
     *
     * <p>Defaults applied here (not in the DTO) so the rule is enforced no matter which
     * adapter calls the service:</p>
     * <ul>
     *   <li>missing priority -&gt; {@link TaskPriority#MEDIUM}</li>
     *   <li>new tasks always start in {@link TaskStatus#TODO}</li>
     * </ul>
     */
    public Task create(TaskCreateRequest request) {
        Instant now = clock.instant();
        Task task = Task.create(
                repository.nextId(),
                request.title().trim(),
                normalise(request.description()),
                TaskStatus.TODO,
                request.priority() == null ? TaskPriority.MEDIUM : request.priority(),
                normalise(request.assignee()),
                request.dueDate(),
                now
        );
        return repository.save(task);
    }

    /**
     * Replaces the editable fields of an existing task (PUT semantics).
     *
     * @throws TaskNotFoundException when the id does not exist
     */
    public Task replace(Long id, TaskUpdateRequest request) {
        Task existing = get(id);
        Task updated = existing.withDetails(
                request.title().trim(),
                normalise(request.description()),
                request.priority() == null ? TaskPriority.MEDIUM : request.priority(),
                normalise(request.assignee()),
                request.dueDate(),
                clock.instant()
        );
        return repository.save(updated);
    }

    /**
     * Moves a task through its lifecycle.
     *
     * <p>Two special cases keep the endpoint pleasant to use:</p>
     * <ul>
     *   <li>requesting the status the task already has is an <b>idempotent no-op</b> — retries
     *       after a network hiccup must not fail;</li>
     *   <li>any other illegal move raises {@link InvalidTaskStateException} (HTTP 409).</li>
     * </ul>
     *
     * @throws TaskNotFoundException      when the id does not exist
     * @throws InvalidTaskStateException  when the transition is not allowed
     */
    public Task changeStatus(Long id, TaskStatusUpdateRequest request) {
        Task existing = get(id);
        TaskStatus target = request.status();

        if (existing.status() == target) {
            return existing;
        }
        if (!existing.status().canTransitionTo(target)) {
            throw new InvalidTaskStateException(existing.status(), target, existing.status().allowedNextStatuses());
        }
        return repository.save(existing.withStatus(target, clock.instant()));
    }

    /**
     * Deletes a task.
     *
     * @throws TaskNotFoundException when the id does not exist
     */
    public void delete(Long id) {
        if (!repository.deleteById(id)) {
            throw new TaskNotFoundException(id);
        }
    }

    // ------------------------------------------------------------------
    // Aggregation
    // ------------------------------------------------------------------

    /**
     * Computes the dashboard numbers in one pass over the store.
     *
     * <p>{@link EnumMap} is used because it is compact and, more importantly, guarantees that
     * every enum constant appears in the JSON — the UI can then render six KPI cards without
     * checking for missing keys.</p>
     */
    public TaskStatsResponse stats() {
        List<Task> all = repository.findAll();
        LocalDate today = LocalDate.now(clock);

        Map<TaskStatus, Long> byStatus = emptyStatusMap();
        Map<TaskPriority, Long> byPriority = emptyPriorityMap();
        long overdue = 0;

        for (Task task : all) {
            byStatus.merge(task.status(), 1L, Long::sum);
            byPriority.merge(task.priority(), 1L, Long::sum);
            if (isOverdue(task, today)) {
                overdue++;
            }
        }

        long total = all.size();
        long done = byStatus.get(TaskStatus.DONE);

        return new TaskStatsResponse(
                total,
                byStatus,
                byPriority,
                overdue,
                completionRate(done, total),
                clock.instant()
        );
    }

    // ------------------------------------------------------------------
    // Helpers (kept private so they cannot be bypassed)
    // ------------------------------------------------------------------

    /**
     * Case-insensitive "contains" search across title and description.
     *
     * @param needle already trimmed and lower-cased, or {@code null} for "match everything"
     */
    private boolean matchesKeyword(Task task, String needle) {
        if (needle == null || needle.isEmpty()) {
            return true;
        }
        boolean inTitle = task.title().toLowerCase(Locale.ROOT).contains(needle);
        boolean inDescription = task.description() != null
                && task.description().toLowerCase(Locale.ROOT).contains(needle);
        return inTitle || inDescription;
    }

    /**
     * Turns {@code "  "} into {@code null} and trims everything else, so the API never stores
     * whitespace-only strings.
     */
    private String normalise(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private boolean isOverdue(Task task, LocalDate today) {
        return task.dueDate() != null && task.dueDate().isBefore(today) && !task.status().isClosed();
    }

    /**
     * @return percentage of finished tasks, rounded to one decimal (0.0 when there is no data)
     */
    private double completionRate(long done, long total) {
        if (total == 0) {
            return 0.0;
        }
        double percentage = done * 100.0 / total;
        // Rounding here (not in the UI) keeps every client consistent.
        return Math.round(percentage * 10.0) / 10.0;
    }

    private Map<TaskStatus, Long> emptyStatusMap() {
        Map<TaskStatus, Long> map = new EnumMap<>(TaskStatus.class);
        for (TaskStatus status : TaskStatus.values()) {
            map.put(status, 0L);
        }
        return map;
    }

    private Map<TaskPriority, Long> emptyPriorityMap() {
        Map<TaskPriority, Long> map = new EnumMap<>(TaskPriority.class);
        for (TaskPriority priority : TaskPriority.values()) {
            map.put(priority, 0L);
        }
        return map;
    }
}
