package com.example.taskflow.api.dto;

import com.example.taskflow.domain.TaskPriority;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Request body for {@code PUT /api/v1/tasks/{id}}.
 *
 * <p>PUT means <b>replace</b>: every editable field is taken from the body, so a field that is
 * omitted is cleared (set to {@code null}) rather than kept. That is the standard HTTP
 * semantics and it keeps the endpoint predictable.</p>
 *
 * <p>{@code status} is intentionally absent — it has its own endpoint
 * ({@code PATCH /api/v1/tasks/{id}/status}) so the state machine is always enforced.</p>
 *
 * @param title       required, 1..120 characters
 * @param description optional, max 1000 characters
 * @param priority    optional; defaults to {@code MEDIUM} when omitted
 * @param assignee    optional, max 80 characters
 * @param dueDate     optional; must not be in the past
 */
public record TaskUpdateRequest(

        @NotBlank(message = "title must not be blank")
        @Size(max = 120, message = "title must be at most 120 characters")
        String title,

        @Size(max = 1000, message = "description must be at most 1000 characters")
        String description,

        TaskPriority priority,

        @Size(max = 80, message = "assignee must be at most 80 characters")
        String assignee,

        @FutureOrPresent(message = "dueDate must be today or in the future")
        LocalDate dueDate
) {
}
