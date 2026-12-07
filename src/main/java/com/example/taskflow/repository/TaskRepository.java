package com.example.taskflow.repository;

import com.example.taskflow.domain.Task;

import java.util.List;
import java.util.Optional;

/**
 * Storage abstraction for tasks.
 *
 * <p>The service depends on this interface, never on a concrete implementation. That single
 * decision is what lets the project run with <b>zero database</b> today and swap in JPA,
 * MongoDB or Redis tomorrow without touching business logic.</p>
 *
 * <p>For a production system this is also the seam where you would introduce
 * {@code @Transactional} and a real {@code JpaRepository}.</p>
 */
public interface TaskRepository {

    /**
     * @return the next value of the id sequence (thread-safe)
     */
    long nextId();

    /**
     * Inserts or overwrites a task.
     *
     * @return the stored task
     */
    Task save(Task task);

    /**
     * @return the task with that id, or {@link Optional#empty()} when it does not exist
     */
    Optional<Task> findById(Long id);

    /**
     * @return every stored task, ordered by id ascending (stable, insertion order)
     */
    List<Task> findAll();

    /**
     * @return {@code true} if a task was removed
     */
    boolean deleteById(Long id);

    /**
     * @return how many tasks are stored
     */
    long count();

    /**
     * Removes everything. Used by tests and by the demo data seeder.
     */
    void clear();
}
