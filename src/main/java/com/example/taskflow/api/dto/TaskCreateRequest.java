package com.example.taskflow.api.dto;

import com.example.taskflow.domain.TaskPriority;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Request body for {@code POST /api/v1/tasks}.
 *
 * <p>Why a separate DTO instead of binding the {@link com.example.taskflow.domain.Task} record
 * directly? Because the wire format and the domain model must be free to evolve independently.
 * A client must not be able to send {@code id} or {@code createdAt}; a DTO makes that
 * impossible by construction.</p>
 *
 * <p>The annotations are <b>Jakarta Bean Validation</b> constraints. They are evaluated
 * automatically because the controller parameter is annotated with {@code @Valid}. When one
 * fails, Spring throws {@code MethodArgumentNotValidException}, which
 * {@link com.example.taskflow.api.GlobalExceptionHandler} turns into an HTTP 400 with a list
 * of field-level messages.</p>
 *
 * @param title       required, 1..120 characters after trimming
 * @param description optional, max 1000 characters
 * @param priority    optional; defaults to {@code MEDIUM} in the service
 * @param assignee    optional owner name, max 80 characters
 * @param dueDate     optional deadline; must not be in the past
 */
public record TaskCreateRequest(

        @NotBlank(message = "title must not be blank")
        @Size(max = 120, message = "title must be at most 120 characters")
        String title,

        @Size(max = 1000, message = "description must be at most 1000 characters")
        String description,

        // Nullable on purpose: when omitted the service applies the default priority.
        TaskPriority priority,

        @Size(max = 80, message = "assignee must be at most 80 characters")
        String assignee,

        @FutureOrPresent(message = "dueDate must be today or in the future")
        LocalDate dueDate
) {
}
