package com.example.taskflow.exception;

/**
 * Thrown when a client asks for a task id that does not exist.
 *
 * <p>Extending {@link RuntimeException} (unchecked) keeps the service signatures clean — no
 * {@code throws} clauses everywhere — while still letting the API return a proper
 * <b>404 Not Found</b>. The translation happens in
 * {@link com.example.taskflow.api.GlobalExceptionHandler}.</p>
 */
public class TaskNotFoundException extends RuntimeException {

    private final Long taskId;

    /**
     * @param taskId the missing identifier, echoed back to the client for easier debugging
     */
    public TaskNotFoundException(Long taskId) {
        super("Task with id " + taskId + " was not found");
        this.taskId = taskId;
    }

    public Long getTaskId() {
        return taskId;
    }
}
