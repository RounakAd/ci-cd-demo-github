package com.example.taskflow.api.dto;

import com.example.taskflow.domain.Task;
import com.example.taskflow.domain.TaskPriority;
import com.example.taskflow.domain.TaskStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;

/**
 * Response body for a single task.
 *
 * <p>A dedicated response type (instead of returning the domain object) gives the API a stable
 * public contract and lets us add client-friendly extras such as
 * {@link #allowedNextStatuses()} — the UI uses that list to enable/disable buttons, so the
 * state machine lives on the server and is not duplicated in JavaScript.</p>
 *
 * @param id                  task id
 * @param title               title
 * @param description         description or {@code null}
 * @param status              current status
 * @param priority            current priority
 * @param assignee            owner or {@code null}
 * @param dueDate             deadline or {@code null}
 * @param overdue             {@code true} when the deadline has passed and the task is still open
 * @param allowedNextStatuses statuses a client may PATCH to right now
 * @param createdAt           creation timestamp
 * @param updatedAt           last update timestamp
 */
public record TaskResponse(
        Long id,
        String title,
        String description,
        TaskStatus status,
        TaskPriority priority,
        String assignee,
        LocalDate dueDate,
        boolean overdue,
        Set<TaskStatus> allowedNextStatuses,
        Instant createdAt,
        Instant updatedAt
) {

    /**
     * Maps the domain object to the wire format.
     *
     * @param task the stored task
     * @param today today's date in the server time zone, used to compute {@code overdue}
     * @return a response object with no reference to internal state
     */
    public static TaskResponse from(Task task, LocalDate today) {
        return new TaskResponse(
                task.id(),
                task.title(),
                task.description(),
                task.status(),
                task.priority(),
                task.assignee(),
                task.dueDate(),
                isOverdue(task, today),
                task.status().allowedNextStatuses(),
                task.createdAt(),
                task.updatedAt()
        );
    }

    /**
     * A task is overdue when it has a deadline in the past and is still open.
     * DONE and ARCHIVED tasks are closed, so a past deadline is no longer a problem.
     */
    private static boolean isOverdue(Task task, LocalDate today) {
        return task.dueDate() != null
                && task.dueDate().isBefore(today)
                && !task.status().isClosed();
    }
}
