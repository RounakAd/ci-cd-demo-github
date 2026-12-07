package com.example.taskflow.api.dto;

import com.example.taskflow.domain.TaskStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Request body for {@code PATCH /api/v1/tasks/{id}/status}.
 *
 * <p>Only one field, but it is still worth its own DTO: it documents the contract in one place,
 * it gives us a {@code @NotNull} error message for free, and it means the status endpoint
 * cannot be abused to change a title.</p>
 *
 * @param status the desired target status; must be one of {@link TaskStatus}
 */
public record TaskStatusUpdateRequest(

        @NotNull(message = "status must not be null")
        TaskStatus status
) {
}
