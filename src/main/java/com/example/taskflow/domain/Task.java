package com.example.taskflow.domain;

import java.time.Instant;
import java.time.LocalDate;

/**
 * The task aggregate — the single object the whole API is about.
 *
 * <p>Implemented as a {@code record}: immutable, with generated accessors
 * ({@code task.title()}), {@code equals}/{@code hashCode}/{@code toString}.</p>
 *
 * <p><b>Why immutable?</b> Immutable objects are safe to store in a
 * {@code ConcurrentHashMap} and safe to hand to other threads without copying. Updates are
 * expressed as "copy with one field changed" via the {@code with...} methods below, which
 * makes the write path in the service easy to read and impossible to get half-updated.</p>
 *
 * <p><b>No database:</b> the object is stored in memory only. See
 * {@link com.example.taskflow.repository.InMemoryTaskRepository}.</p>
 *
 * @param id          server-assigned identifier, monotonically increasing
 * @param title       short summary, required, max 120 chars (validated at the API edge)
 * @param description optional long text, may be {@code null}
 * @param status      current lifecycle state, never {@code null}
 * @param priority    business priority, never {@code null}
 * @param assignee    optional owner name, may be {@code null}
 * @param dueDate     optional deadline, may be {@code null}
 * @param createdAt   creation timestamp (UTC), never changes
 * @param updatedAt   last modification timestamp (UTC)
 */
public record Task(
        Long id,
        String title,
        String description,
        TaskStatus status,
        TaskPriority priority,
        String assignee,
        LocalDate dueDate,
        Instant createdAt,
        Instant updatedAt
) {

    /**
     * Convenience factory used by the service when a brand new task is created.
     * Keeps the timestamp handling in one place so every task is born consistently.
     *
     * @param id          identifier from the repository sequence
     * @param title       already trimmed title
     * @param description already normalised description (blank -> null)
     * @param status      initial status
     * @param priority    initial priority
     * @param assignee    already normalised assignee (blank -> null)
     * @param dueDate     optional deadline
     * @param now         the current instant, injected via {@link java.time.Clock}
     * @return a fully populated, immutable task
     */
    public static Task create(Long id,
                              String title,
                              String description,
                              TaskStatus status,
                              TaskPriority priority,
                              String assignee,
                              LocalDate dueDate,
                              Instant now) {
        return new Task(id, title, description, status, priority, assignee, dueDate, now, now);
    }

    /**
     * Returns a copy with a new status and a refreshed {@code updatedAt}.
     * {@code createdAt} and every other field are preserved.
     */
    public Task withStatus(TaskStatus newStatus, Instant now) {
        return new Task(id, title, description, newStatus, priority, assignee, dueDate, createdAt, now);
    }

    /**
     * Returns a copy with the editable fields replaced (used by {@code PUT /api/v1/tasks/{id}}).
     * Status, id and {@code createdAt} are deliberately *not* editable here: the status has its
     * own dedicated endpoint so that the state machine in {@link TaskStatus} is always enforced.
     */
    public Task withDetails(String newTitle,
                            String newDescription,
                            TaskPriority newPriority,
                            String newAssignee,
                            LocalDate newDueDate,
                            Instant now) {
        return new Task(id, newTitle, newDescription, status, newPriority, newAssignee, newDueDate, createdAt, now);
    }
}
