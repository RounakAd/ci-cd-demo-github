package com.example.taskflow.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the immutable {@link Task} record and its copy methods.
 */
class TaskTest {

    private static final Instant CREATED = Instant.parse("2026-12-07T10:00:00Z");
    private static final Instant LATER = Instant.parse("2026-12-08T09:30:00Z");

    private Task sample() {
        return Task.create(1L, "Write tests", "Cover every branch", TaskStatus.TODO,
                TaskPriority.HIGH, "Soumili", LocalDate.of(2026, 12, 20), CREATED);
    }

    @Test
    @DisplayName("create() sets both timestamps to the same instant")
    void createSetsTimestamps() {
        Task task = sample();

        assertThat(task.id()).isEqualTo(1L);
        assertThat(task.createdAt()).isEqualTo(CREATED);
        assertThat(task.updatedAt()).isEqualTo(CREATED);
        assertThat(task.status()).isEqualTo(TaskStatus.TODO);
    }

    @Test
    @DisplayName("withStatus() changes only the status and updatedAt")
    void withStatusKeepsEverythingElse() {
        Task original = sample();
        Task updated = original.withStatus(TaskStatus.IN_PROGRESS, LATER);

        assertThat(updated.status()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(updated.updatedAt()).isEqualTo(LATER);
        // Immutability: the original object is untouched.
        assertThat(original.status()).isEqualTo(TaskStatus.TODO);
        assertThat(original.updatedAt()).isEqualTo(CREATED);
        assertThat(updated.createdAt()).isEqualTo(CREATED);
        assertThat(updated.title()).isEqualTo(original.title());
    }

    @Test
    @DisplayName("withDetails() replaces editable fields but keeps id, status and createdAt")
    void withDetailsKeepsIdentityAndStatus() {
        Task original = sample();
        Task updated = original.withDetails("New title", null, TaskPriority.LOW,
                null, LocalDate.of(2026, 12, 31), LATER);

        assertThat(updated.title()).isEqualTo("New title");
        assertThat(updated.description()).isNull();
        assertThat(updated.priority()).isEqualTo(TaskPriority.LOW);
        assertThat(updated.assignee()).isNull();
        assertThat(updated.dueDate()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(updated.updatedAt()).isEqualTo(LATER);

        // Identity and lifecycle are preserved by design.
        assertThat(updated.id()).isEqualTo(1L);
        assertThat(updated.status()).isEqualTo(TaskStatus.TODO);
        assertThat(updated.createdAt()).isEqualTo(CREATED);
    }

    @Test
    @DisplayName("records compare by value, which is what the in-memory store relies on")
    void recordEquality() {
        Task first = sample();
        Task second = sample();

        assertThat(first).isEqualTo(second);
        assertThat(first.hashCode()).isEqualTo(second.hashCode());
        assertThat(first.toString()).contains("Write tests");
        assertThat(first).isNotEqualTo(first.withStatus(TaskStatus.DONE, LATER));
    }
}
