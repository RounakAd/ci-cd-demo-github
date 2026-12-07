package com.example.taskflow.bootstrap;

import com.example.taskflow.domain.Task;
import com.example.taskflow.domain.TaskStatus;
import com.example.taskflow.repository.InMemoryTaskRepository;
import com.example.taskflow.service.TaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the demo data seeder, including its idempotency.
 *
 * <p>The seeder runs on every application start, so "does nothing when data
 * already exists" is not a nicety — without it a container restart would
 * duplicate the sample board every time.</p>
 */
class TaskDataSeederTest {

    private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");

    private InMemoryTaskRepository repository;
    private TaskService service;
    private TaskDataSeeder seeder;

    @BeforeEach
    void setUp() {
        repository = new InMemoryTaskRepository();
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        service = new TaskService(repository, clock);
        seeder = new TaskDataSeeder(service, clock);
    }

    @Test
    @DisplayName("seeds four sample tasks into an empty store")
    void seedsWhenEmpty() throws Exception {
        seeder.run(new DefaultApplicationArguments(new String[0]));

        assertThat(repository.count()).isEqualTo(4);
        assertThat(repository.findAll()).extracting(Task::title)
                .contains("Set up the CI pipeline", "Publish the Docker image");
    }

    @Test
    @DisplayName("the sample board contains one deliberately overdue task")
    void seedsAnOverdueTask() throws Exception {
        seeder.run(new DefaultApplicationArguments(new String[0]));

        assertThat(service.stats().overdue()).isEqualTo(1);
        assertThat(service.stats().byStatus()).containsEntry(TaskStatus.TODO, 4L);
    }

    @Test
    @DisplayName("does nothing when the store already has data")
    void isIdempotent() throws Exception {
        seeder.run(new DefaultApplicationArguments(new String[0]));
        seeder.run(new DefaultApplicationArguments(new String[0]));

        // Running twice must not double the data.
        assertThat(repository.count()).isEqualTo(4);
    }
}
