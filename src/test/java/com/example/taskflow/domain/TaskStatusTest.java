package com.example.taskflow.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the task lifecycle state machine.
 *
 * <p>These tests need no Spring context and run in milliseconds. They are the
 * cheapest kind of test and the most valuable one here: the transition table is
 * the only non-obvious rule in the domain.</p>
 */
class TaskStatusTest {

    @Test
    @DisplayName("TODO can move to IN_PROGRESS, DONE or ARCHIVED")
    void todoTransitions() {
        assertThat(TaskStatus.TODO.canTransitionTo(TaskStatus.IN_PROGRESS)).isTrue();
        assertThat(TaskStatus.TODO.canTransitionTo(TaskStatus.DONE)).isTrue();
        assertThat(TaskStatus.TODO.canTransitionTo(TaskStatus.ARCHIVED)).isTrue();
        assertThat(TaskStatus.TODO.canTransitionTo(TaskStatus.TODO)).isFalse();
    }

    @Test
    @DisplayName("IN_PROGRESS can go back to TODO, forward to DONE, or be archived")
    void inProgressTransitions() {
        assertThat(TaskStatus.IN_PROGRESS.canTransitionTo(TaskStatus.TODO)).isTrue();
        assertThat(TaskStatus.IN_PROGRESS.canTransitionTo(TaskStatus.DONE)).isTrue();
        assertThat(TaskStatus.IN_PROGRESS.canTransitionTo(TaskStatus.ARCHIVED)).isTrue();
    }

    @Test
    @DisplayName("DONE can be reopened to IN_PROGRESS or archived, but not reset to TODO")
    void doneTransitions() {
        assertThat(TaskStatus.DONE.canTransitionTo(TaskStatus.IN_PROGRESS)).isTrue();
        assertThat(TaskStatus.DONE.canTransitionTo(TaskStatus.ARCHIVED)).isTrue();
        assertThat(TaskStatus.DONE.canTransitionTo(TaskStatus.TODO)).isFalse();
    }

    @Test
    @DisplayName("ARCHIVED is terminal: no transition is allowed")
    void archivedIsTerminal() {
        assertThat(TaskStatus.ARCHIVED.allowedNextStatuses()).isEmpty();
        for (TaskStatus target : TaskStatus.values()) {
            assertThat(TaskStatus.ARCHIVED.canTransitionTo(target)).isFalse();
        }
    }

    @ParameterizedTest
    @EnumSource(TaskStatus.class)
    @DisplayName("allowedNextStatuses() is consistent with canTransitionTo()")
    void allowedNextStatusesMatchThePredicate(TaskStatus source) {
        for (TaskStatus target : TaskStatus.values()) {
            assertThat(source.allowedNextStatuses().contains(target))
                    .as("%s -> %s", source, target)
                    .isEqualTo(source.canTransitionTo(target));
        }
    }

    @Test
    @DisplayName("Only DONE and ARCHIVED count as closed")
    void closedStatuses() {
        assertThat(TaskStatus.DONE.isClosed()).isTrue();
        assertThat(TaskStatus.ARCHIVED.isClosed()).isTrue();
        assertThat(TaskStatus.TODO.isClosed()).isFalse();
        assertThat(TaskStatus.IN_PROGRESS.isClosed()).isFalse();
    }
}
