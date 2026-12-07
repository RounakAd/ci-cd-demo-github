package com.example.taskflow.exception;

import com.example.taskflow.domain.TaskStatus;

import java.util.Set;

/**
 * Thrown when a client tries an illegal lifecycle transition, for example
 * {@code ARCHIVED -> TODO}.
 *
 * <p>Mapped to <b>409 Conflict</b>: the request itself is well formed (so not a 400), but it
 * contradicts the current state of the resource (so not a 422/500 either).</p>
 */
public class InvalidTaskStateException extends RuntimeException {

    private final TaskStatus currentStatus;
    private final TaskStatus requestedStatus;
    private final Set<TaskStatus> allowed;

    /**
     * @param currentStatus   the status the task has right now
     * @param requestedStatus the status the client asked for
     * @param allowed         the statuses that would have been legal (included in the error
     *                        body so the client can self-correct without reading the docs)
     */
    public InvalidTaskStateException(TaskStatus currentStatus, TaskStatus requestedStatus, Set<TaskStatus> allowed) {
        super("Cannot change status from " + currentStatus + " to " + requestedStatus
                + ". Allowed from " + currentStatus + ": " + allowed);
        this.currentStatus = currentStatus;
        this.requestedStatus = requestedStatus;
        this.allowed = allowed;
    }

    public TaskStatus getCurrentStatus() {
        return currentStatus;
    }

    public TaskStatus getRequestedStatus() {
        return requestedStatus;
    }

    public Set<TaskStatus> getAllowed() {
        return allowed;
    }
}
