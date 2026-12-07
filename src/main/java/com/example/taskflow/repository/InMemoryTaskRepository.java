package com.example.taskflow.repository;

import com.example.taskflow.domain.Task;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory implementation of {@link TaskRepository}.
 *
 * <p>This is the "no database" decision in code: tasks live in a
 * {@link ConcurrentHashMap} inside the JVM. That means:</p>
 * <ul>
 *   <li>the app starts in ~2 seconds and needs no external service;</li>
 *   <li>CI does not need Testcontainers or a database service container;</li>
 *   <li><b>data is lost on restart</b>, and running two replicas gives two independent
 *       stores. That is acceptable for a demo/teaching project — the README explains
 *       exactly where to plug in a real database.</li>
 * </ul>
 *
 * <p>{@code ConcurrentHashMap} + {@code AtomicLong} make the store thread-safe without any
 * explicit {@code synchronized} blocks, which matters because Tomcat handles each request on
 * a different thread.</p>
 *
 * <p>{@code @Repository} is a {@code @Component} stereotype: it is picked up by component
 * scanning and registered as a singleton bean.</p>
 */
@Repository
public class InMemoryTaskRepository implements TaskRepository {

    /** The store. Key = task id, value = immutable task snapshot. */
    private final ConcurrentMap<Long, Task> store = new ConcurrentHashMap<>();

    /** Id generator. Starts at 0, the first call returns 1. */
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public long nextId() {
        // incrementAndGet is atomic: two concurrent POSTs can never receive the same id.
        return sequence.incrementAndGet();
    }

    @Override
    public Task save(Task task) {
        store.put(task.id(), task);
        return task;
    }

    @Override
    public Optional<Task> findById(Long id) {
        // A null id can arrive from a hand-written request; Optional keeps callers branch-free.
        return id == null ? Optional.empty() : Optional.ofNullable(store.get(id));
    }

    @Override
    public List<Task> findAll() {
        // ConcurrentHashMap has no order, so we sort by id to get a deterministic response.
        // Deterministic output matters: assertions in tests and cached HTTP responses rely on it.
        return store.values().stream()
                .sorted(Comparator.comparing(Task::id))
                .toList();
    }

    @Override
    public boolean deleteById(Long id) {
        return id != null && store.remove(id) != null;
    }

    @Override
    public long count() {
        return store.size();
    }

    @Override
    public void clear() {
        store.clear();
        // Reset the sequence too, so a cleared store behaves like a fresh application.
        sequence.set(0);
    }
}
