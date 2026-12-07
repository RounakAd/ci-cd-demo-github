package com.example.taskflow.domain;

/**
 * Business priority of a task.
 *
 * <p>A simple enum (instead of a free-text string) gives us:</p>
 * <ul>
 *   <li>automatic 400 responses when a client sends an unknown value;</li>
 *   <li>a stable set of values to group by in {@code GET /api/v1/tasks/stats};</li>
 *   <li>an explicit declaration order, which the UI uses for its dropdown.</li>
 * </ul>
 */
public enum TaskPriority {

    /** Nice to have. */
    LOW,

    /** Default priority for new tasks. */
    MEDIUM,

    /** Must be delivered soon. */
    HIGH,

    /** Blocking other work. */
    CRITICAL
}
