package com.example.taskflow.api.dto;

import com.example.taskflow.domain.TaskPriority;
import com.example.taskflow.domain.TaskStatus;

import java.time.Instant;
import java.util.Map;

/**
 * Response body for {@code GET /api/v1/tasks/stats}.
 *
 * <p>Everything a dashboard needs in a single round trip: totals per status, totals per
 * priority, how many tasks are overdue, and the completion rate. The UI renders its KPI row
 * straight from this object.</p>
 *
 * @param total          number of stored tasks
 * @param byStatus       count per status; every enum constant is present, even with value 0,
 *                       so the UI never has to null-check
 * @param byPriority     count per priority; same "always present" guarantee
 * @param overdue        tasks with a past deadline that are still open
 * @param completionRate percentage (0..100, one decimal) of tasks in status {@code DONE}
 * @param generatedAt    server timestamp of the calculation
 */
public record TaskStatsResponse(
        long total,
        Map<TaskStatus, Long> byStatus,
        Map<TaskPriority, Long> byPriority,
        long overdue,
        double completionRate,
        Instant generatedAt
) {
}
