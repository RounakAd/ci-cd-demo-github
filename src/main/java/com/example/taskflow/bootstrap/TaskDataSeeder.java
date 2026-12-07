package com.example.taskflow.bootstrap;

import com.example.taskflow.api.dto.TaskCreateRequest;
import com.example.taskflow.domain.TaskPriority;
import com.example.taskflow.service.TaskService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Inserts a few sample tasks at startup so the UI is not empty on first visit.
 *
 * <p>Two things make this safe for real deployments:</p>
 * <ul>
 *   <li>{@code @ConditionalOnProperty} — the bean only exists when
 *       {@code app.seed-data=true}; tests and production profiles switch it off with one line
 *       of configuration;</li>
 *   <li>it never overwrites data: if the store already contains tasks, it does nothing.</li>
 * </ul>
 *
 * <p>{@link ApplicationRunner} runs once, after the context is ready and before the
 * application is considered "started" — which is exactly when demo data should appear.</p>
 */
@Component
@ConditionalOnProperty(prefix = "app", name = "seed-data", havingValue = "true", matchIfMissing = true)
public class TaskDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(TaskDataSeeder.class);

    private final TaskService taskService;
    private final Clock clock;

    public TaskDataSeeder(TaskService taskService, Clock clock) {
        this.taskService = taskService;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        // Idempotent: restarting the container must not duplicate the sample board.
        if (taskService.stats().total() > 0) {
            log.info("Seed data skipped: the task store is not empty");
            return;
        }

        LocalDate today = LocalDate.now(clock);

        taskService.create(new TaskCreateRequest(
                "Set up the CI pipeline",
                "Build, test and coverage must run on every pull request.",
                TaskPriority.HIGH,
                "Soumili",
                today.plusDays(3)));

        taskService.create(new TaskCreateRequest(
                "Publish the Docker image",
                "Push to GHCR and Docker Hub using repository secrets.",
                TaskPriority.CRITICAL,
                "DevOps",
                today.plusDays(1)));

        taskService.create(new TaskCreateRequest(
                "Write the onboarding guide",
                "Explain how to run the stack locally in three commands.",
                TaskPriority.MEDIUM,
                "Docs team",
                today.minusDays(2))); // deliberately overdue -> exercises the overdue KPI

        taskService.create(new TaskCreateRequest(
                "Review pull request #42",
                null,
                TaskPriority.LOW,
                null,
                null));

        log.info("Seeded {} sample tasks", taskService.stats().total());
    }
}
