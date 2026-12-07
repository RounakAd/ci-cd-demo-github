package com.example.taskflow.domain;

import java.util.Map;
import java.util.Set;

/**
 * Lifecycle states a {@link Task} can be in, plus the state machine that governs
 * which transitions are legal.
 *
 * <pre>
 *   TODO  ──► IN_PROGRESS ──► DONE ──► ARCHIVED
 *     │            │            ▲
 *     └────────────┴────────────┘   (DONE may be reopened to IN_PROGRESS)
 * </pre>
 *
 * <p>Encoding the rules in the enum (instead of scattering {@code if} statements in the
 * service) means the API can never move a task into an inconsistent state, and the rules
 * are trivially unit-testable.</p>
 */
public enum TaskStatus {

    /** Created, not started yet. */
    TODO,

    /** Someone is actively working on it. */
    IN_PROGRESS,

    /** Finished. Can be reopened back to {@link #IN_PROGRESS}. */
    DONE,

    /** Terminal state: hidden from the active board, kept for history. */
    ARCHIVED;

    /**
     * Adjacency list of the state machine.
     *
     * <p>{@link Map#of} creates an immutable map, so no code can mutate the rules at runtime.
     * Every constant must have an entry, otherwise {@link #canTransitionTo(TaskStatus)}
     * would silently deny everything (fail-closed, which is the safe default).</p>
     */
    private static final Map<TaskStatus, Set<TaskStatus>> ALLOWED_TRANSITIONS = Map.of(
            TODO, Set.of(IN_PROGRESS, DONE, ARCHIVED),
            IN_PROGRESS, Set.of(TODO, DONE, ARCHIVED),
            DONE, Set.of(IN_PROGRESS, ARCHIVED),
            ARCHIVED, Set.of()
    );

    /**
     * @param next the desired target status
     * @return {@code true} when moving from {@code this} to {@code next} is allowed
     */
    public boolean canTransitionTo(TaskStatus next) {
        // getOrDefault keeps this method total: an unknown/missing key simply allows nothing.
        return ALLOWED_TRANSITIONS.getOrDefault(this, Set.of()).contains(next);
    }

    /**
     * @return the statuses reachable from this one (empty for the terminal {@link #ARCHIVED})
     */
    public Set<TaskStatus> allowedNextStatuses() {
        return ALLOWED_TRANSITIONS.getOrDefault(this, Set.of());
    }

    /**
     * @return {@code true} when the task no longer counts as "open work"
     */
    public boolean isClosed() {
        return this == DONE || this == ARCHIVED;
    }
}
