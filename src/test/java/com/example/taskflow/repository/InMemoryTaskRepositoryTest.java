package com.example.taskflow.repository;

import com.example.taskflow.domain.Task;
import com.example.taskflow.domain.TaskPriority;
import com.example.taskflow.domain.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the in-memory store.
 *
 * <p>No Spring context: the class is instantiated with {@code new}, which keeps the
 * feedback loop at a few milliseconds.</p>
 */
class InMemoryTaskRepositoryTest {

    private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");

    private InMemoryTaskRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InMemoryTaskRepository();
    }

    private Task task(long id, String title) {
        return Task.create(id, title, null, TaskStatus.TODO, TaskPriority.MEDIUM, null, null, NOW);
    }

    @Test
    @DisplayName("nextId() returns 1, 2, 3, ... and never repeats")
    void nextIdIsMonotonic() {
        assertThat(repository.nextId()).isEqualTo(1L);
        assertThat(repository.nextId()).isEqualTo(2L);
        assertThat(repository.nextId()).isEqualTo(3L);
    }

    @Test
    @DisplayName("save() stores the task and count() reflects it")
    void saveAndCount() {
        repository.save(task(1, "first"));

        assertThat(repository.count()).isEqualTo(1);
        assertThat(repository.findById(1L)).contains(task(1, "first"));
    }

    @Test
    @DisplayName("save() on an existing id overwrites it (upsert)")
    void saveOverwritesExistingId() {
        repository.save(task(1, "first"));
        repository.save(task(1, "second"));

        assertThat(repository.count()).isEqualTo(1);
        assertThat(repository.findById(1L)).get().extracting(Task::title).isEqualTo("second");
    }

    @Test
    @DisplayName("findById() returns empty for unknown and null ids")
    void findByIdMissing() {
        assertThat(repository.findById(99L)).isEmpty();
        assertThat(repository.findById(null)).isEmpty();
    }

    @Test
    @DisplayName("findAll() is ordered by id, not by hash order")
    void findAllIsSortedById() {
        // Insertion order is deliberately scrambled: ConcurrentHashMap has no order.
        repository.save(task(3, "third"));
        repository.save(task(1, "first"));
        repository.save(task(2, "second"));

        List<Task> all = repository.findAll();

        assertThat(all).extracting(Task::id).containsExactly(1L, 2L, 3L);
    }

    @Test
    @DisplayName("findAll() on an empty store returns an empty list, not null")
    void findAllEmpty() {
        assertThat(repository.findAll()).isEmpty();
    }

    @Test
    @DisplayName("deleteById() reports whether something was removed")
    void deleteById() {
        repository.save(task(1, "first"));

        assertThat(repository.deleteById(1L)).isTrue();
        assertThat(repository.deleteById(1L)).isFalse();
        assertThat(repository.deleteById(null)).isFalse();        assertThat(repository.count()).isZero();
    }

    @Test
    @DisplayName("clear() empties the store and resets the id sequence")
    void clearResetsEverything() {
        repository.save(task(1, "first"));
        repository.clear();

        assertThat(repository.count()).isZero();
        assertThat(repository.findAll()).isEmpty();
        // A cleared store behaves like a brand new application.
        assertThat(repository.nextId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("dueDate is optional and does not affect storage")
    void storesOptionalFields() {
        Task withDate = Task.create(1L, "dated", "desc", TaskStatus.TODO, TaskPriority.HIGH,
                "Soumili", LocalDate.of(2026, 12, 24), NOW);
        repository.save(withDate);

        assertThat(repository.findById(1L)).get()
                .extracting(Task::dueDate)
                .isEqualTo(LocalDate.of(2026, 12, 24));
    }
}
