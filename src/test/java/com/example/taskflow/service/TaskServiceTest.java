package com.example.taskflow.service;

import com.example.taskflow.api.dto.TaskCreateRequest;
import com.example.taskflow.api.dto.TaskStatsResponse;
import com.example.taskflow.api.dto.TaskStatusUpdateRequest;
import com.example.taskflow.api.dto.TaskUpdateRequest;
import com.example.taskflow.domain.Task;
import com.example.taskflow.domain.TaskPriority;
import com.example.taskflow.domain.TaskStatus;
import com.example.taskflow.exception.InvalidTaskStateException;
import com.example.taskflow.exception.TaskNotFoundException;
import com.example.taskflow.repository.InMemoryTaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link TaskService} — the class that holds all the business rules.
 *
 * <p>Two deliberate choices:</p>
 * <ul>
 *   <li><b>No mocks.</b> A real {@link InMemoryTaskRepository} is used because it is fast
 *       and deterministic. Mocking it would test the mock, not the logic.</li>
 *   <li><b>A fixed {@link Clock}.</b> "Now" is always 2026-12-07T10:00:00Z, so timestamps,
 *       overdue detection and completion rates are exact values in assertions instead of
 *       "roughly now".</li>
 * </ul>
 */
class TaskServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-07T10:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 7);

    private InMemoryTaskRepository repository;
    private TaskService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryTaskRepository();
        Clock clock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        service = new TaskService(repository, clock);
    }

    /** Helper: creates a task through the service with only the title specified. */
    private Task create(String title) {
        return service.create(new TaskCreateRequest(title, null, null, null, null));
    }

    /** Helper: creates a task with a due date relative to "today". */
    private Task createWithDueDate(String title, LocalDate dueDate, TaskStatus status) {
        Task task = service.create(new TaskCreateRequest(title, null, TaskPriority.MEDIUM, null, dueDate));
        if (status != TaskStatus.TODO) {
            task = service.changeStatus(task.id(), new TaskStatusUpdateRequest(status));
        }
        return task;
    }

    // =====================================================================
    //  create
    // =====================================================================
    @Nested
    @DisplayName("create()")
    class Create {

        @Test
        @DisplayName("applies defaults: status TODO, priority MEDIUM, timestamps from the clock")
        void appliesDefaults() {
            Task task = create("Write the README");

            assertThat(task.id()).isEqualTo(1L);
            assertThat(task.status()).isEqualTo(TaskStatus.TODO);
            assertThat(task.priority()).isEqualTo(TaskPriority.MEDIUM);
            assertThat(task.createdAt()).isEqualTo(FIXED_NOW);
            assertThat(task.updatedAt()).isEqualTo(FIXED_NOW);
        }

        @Test
        @DisplayName("keeps an explicit priority")
        void keepsExplicitPriority() {
            Task task = service.create(new TaskCreateRequest("Ship it", null, TaskPriority.CRITICAL, null, null));

            assertThat(task.priority()).isEqualTo(TaskPriority.CRITICAL);
        }

        @Test
        @DisplayName("trims the title and turns blank optional fields into null")
        void normalisesText() {
            Task task = service.create(new TaskCreateRequest("  Padded title  ", "   ", null, "  ", null));

            assertThat(task.title()).isEqualTo("Padded title");
            assertThat(task.description()).isNull();
            assertThat(task.assignee()).isNull();
        }

        @Test
        @DisplayName("keeps meaningful description and assignee values, trimmed")
        void keepsOptionalValues() {
            Task task = service.create(new TaskCreateRequest(
                    "Task", "  some detail  ", TaskPriority.LOW, "  Soumili  ", TODAY.plusDays(2)));

            assertThat(task.description()).isEqualTo("some detail");
            assertThat(task.assignee()).isEqualTo("Soumili");
            assertThat(task.dueDate()).isEqualTo(TODAY.plusDays(2));
        }

        @Test
        @DisplayName("assigns increasing ids")
        void assignsIncreasingIds() {
            create("one");
            create("two");

            assertThat(repository.findAll()).extracting(Task::id).containsExactly(1L, 2L);
        }
    }

    // =====================================================================
    //  get
    // =====================================================================
    @Nested
    @DisplayName("get()")
    class Get {

        @Test
        @DisplayName("returns an existing task")
        void returnsExisting() {
            Task created = create("Find me");

            assertThat(service.get(created.id()).title()).isEqualTo("Find me");
        }

        @Test
        @DisplayName("throws TaskNotFoundException for an unknown id")
        void throwsWhenMissing() {
            assertThatThrownBy(() -> service.get(404L))
                    .isInstanceOf(TaskNotFoundException.class)
                    .hasMessageContaining("404")
                    .satisfies(ex -> assertThat(((TaskNotFoundException) ex).getTaskId()).isEqualTo(404L));
        }
    }

    // =====================================================================
    //  search
    // =====================================================================
    @Nested
    @DisplayName("search()")
    class Search {

        @BeforeEach
        void seed() {
            service.create(new TaskCreateRequest("Deploy to production", "Use the blue-green strategy",
                    TaskPriority.HIGH, "DevOps", TODAY.plusDays(1)));
            service.create(new TaskCreateRequest("Write documentation", "Explain the pipeline",
                    TaskPriority.LOW, "Docs", null));
            service.create(new TaskCreateRequest("Fix login bug", null,
                    TaskPriority.CRITICAL, "Soumili", null));
        }

        @Test
        @DisplayName("without filters returns everything, paginated")
        void noFilters() {
            PageResult<Task> page = service.search(null, null, null, 0, 10);

            assertThat(page.content()).hasSize(3);
            assertThat(page.totalElements()).isEqualTo(3);
            assertThat(page.totalPages()).isEqualTo(1);
        }

        @Test
        @DisplayName("filters by status")
        void byStatus() {
            assertThat(service.search(TaskStatus.TODO, null, null, 0, 10).content()).hasSize(3);
            assertThat(service.search(TaskStatus.DONE, null, null, 0, 10).content()).isEmpty();
        }

        @Test
        @DisplayName("filters by priority")
        void byPriority() {
            PageResult<Task> page = service.search(null, TaskPriority.CRITICAL, null, 0, 10);

            assertThat(page.content()).hasSize(1);
            assertThat(page.content().get(0).title()).isEqualTo("Fix login bug");
        }

        @Test
        @DisplayName("keyword matches the title, case-insensitively")
        void byKeywordInTitle() {
            PageResult<Task> page = service.search(null, null, "DOCUMENTATION", 0, 10);

            assertThat(page.content()).extracting(Task::title).containsExactly("Write documentation");
        }

        @Test
        @DisplayName("keyword matches the description")
        void byKeywordInDescription() {
            PageResult<Task> page = service.search(null, null, "blue-green", 0, 10);

            assertThat(page.content()).extracting(Task::title).containsExactly("Deploy to production");
        }

        @Test
        @DisplayName("keyword is trimmed and ignores a null description")
        void byKeywordTrimmed() {
            // "login" exists only in a title; the other tasks have null descriptions,
            // which must not cause a NullPointerException.
            PageResult<Task> page = service.search(null, null, "  login  ", 0, 10);

            assertThat(page.content()).hasSize(1);
        }

        @Test
        @DisplayName("blank keyword is treated as 'no keyword filter'")
        void blankKeywordIsIgnored() {
            assertThat(service.search(null, null, "   ", 0, 10).content()).hasSize(3);
        }

        @Test
        @DisplayName("keyword without matches returns an empty page")
        void noMatches() {
            PageResult<Task> page = service.search(null, null, "kubernetes", 0, 10);

            assertThat(page.content()).isEmpty();
            assertThat(page.totalElements()).isZero();
            assertThat(page.totalPages()).isZero();
        }

        @Test
        @DisplayName("filters combine with AND")
        void combinedFilters() {
            PageResult<Task> page = service.search(TaskStatus.TODO, TaskPriority.HIGH, "deploy", 0, 10);

            assertThat(page.content()).extracting(Task::title).containsExactly("Deploy to production");
        }

        @Test
        @DisplayName("paginates the filtered result")
        void pagination() {
            PageResult<Task> first = service.search(null, null, null, 0, 2);
            PageResult<Task> second = service.search(null, null, null, 1, 2);

            assertThat(first.content()).hasSize(2);
            assertThat(first.totalPages()).isEqualTo(2);
            assertThat(first.hasNext()).isTrue();
            assertThat(second.content()).hasSize(1);
            assertThat(second.hasNext()).isFalse();
        }

        @Test
        @DisplayName("a page past the end is empty, not an exception")
        void pagePastTheEnd() {
            PageResult<Task> page = service.search(null, null, null, 10, 2);

            assertThat(page.content()).isEmpty();
            assertThat(page.totalElements()).isEqualTo(3);
        }
    }

    // =====================================================================
    //  replace
    // =====================================================================
    @Nested
    @DisplayName("replace()")
    class Replace {

        @Test
        @DisplayName("replaces every editable field and bumps updatedAt")
        void replacesFields() {
            Task original = create("Old title");

            Task updated = service.replace(original.id(), new TaskUpdateRequest(
                    "New title", "New description", TaskPriority.HIGH, "Soumili", TODAY.plusDays(5)));

            assertThat(updated.title()).isEqualTo("New title");
            assertThat(updated.description()).isEqualTo("New description");
            assertThat(updated.priority()).isEqualTo(TaskPriority.HIGH);
            assertThat(updated.assignee()).isEqualTo("Soumili");
            assertThat(updated.dueDate()).isEqualTo(TODAY.plusDays(5));
            assertThat(updated.createdAt()).isEqualTo(FIXED_NOW);
            assertThat(updated.updatedAt()).isEqualTo(FIXED_NOW);
            // Status is untouched by PUT: it has its own endpoint.
            assertThat(updated.status()).isEqualTo(TaskStatus.TODO);
        }

        @Test
        @DisplayName("a missing priority falls back to MEDIUM (PUT replaces, it does not merge)")
        void missingPriorityFallsBackToDefault() {
            Task original = service.create(new TaskCreateRequest("Task", null, TaskPriority.CRITICAL, "owner", null));

            Task updated = service.replace(original.id(),
                    new TaskUpdateRequest("Task", null, null, null, null));

            assertThat(updated.priority()).isEqualTo(TaskPriority.MEDIUM);
            assertThat(updated.assignee()).isNull();
        }

        @Test
        @DisplayName("throws TaskNotFoundException for an unknown id")
        void throwsWhenMissing() {
            TaskUpdateRequest request = new TaskUpdateRequest("x", null, null, null, null);

            assertThatThrownBy(() -> service.replace(999L, request))
                    .isInstanceOf(TaskNotFoundException.class);
        }
    }

    // =====================================================================
    //  changeStatus
    // =====================================================================
    @Nested
    @DisplayName("changeStatus()")
    class ChangeStatus {

        @Test
        @DisplayName("performs a legal transition and bumps updatedAt")
        void legalTransition() {
            Task task = create("Move me");

            Task moved = service.changeStatus(task.id(), new TaskStatusUpdateRequest(TaskStatus.IN_PROGRESS));

            assertThat(moved.status()).isEqualTo(TaskStatus.IN_PROGRESS);
            assertThat(moved.updatedAt()).isEqualTo(FIXED_NOW);
        }

        @Test
        @DisplayName("requesting the current status is an idempotent no-op")
        void sameStatusIsNoOp() {
            Task task = create("Stay");

            Task same = service.changeStatus(task.id(), new TaskStatusUpdateRequest(TaskStatus.TODO));

            assertThat(same.status()).isEqualTo(TaskStatus.TODO);
            assertThat(same.updatedAt()).isEqualTo(task.updatedAt());
        }

        @Test
        @DisplayName("an illegal transition throws InvalidTaskStateException with the allowed set")
        void illegalTransition() {
            Task task = service.create(new TaskCreateRequest("Done already", null, null, null, null));
            Task done = service.changeStatus(task.id(), new TaskStatusUpdateRequest(TaskStatus.DONE));

            assertThatThrownBy(() -> service.changeStatus(done.id(),
                    new TaskStatusUpdateRequest(TaskStatus.TODO)))
                    .isInstanceOf(InvalidTaskStateException.class)
                    .satisfies(ex -> {
                        InvalidTaskStateException invalid = (InvalidTaskStateException) ex;
                        assertThat(invalid.getCurrentStatus()).isEqualTo(TaskStatus.DONE);
                        assertThat(invalid.getRequestedStatus()).isEqualTo(TaskStatus.TODO);
                        assertThat(invalid.getAllowed()).containsExactlyInAnyOrder(
                                TaskStatus.IN_PROGRESS, TaskStatus.ARCHIVED);
                    });
        }

        @Test
        @DisplayName("archiving is terminal: no further transition is possible")
        void archivedIsTerminal() {
            Task task = create("Archive me");
            Task archived = service.changeStatus(task.id(), new TaskStatusUpdateRequest(TaskStatus.ARCHIVED));

            assertThatThrownBy(() -> service.changeStatus(archived.id(),
                    new TaskStatusUpdateRequest(TaskStatus.TODO)))
                    .isInstanceOf(InvalidTaskStateException.class);
        }

        @Test
        @DisplayName("throws TaskNotFoundException for an unknown id")
        void throwsWhenMissing() {
            TaskStatusUpdateRequest request = new TaskStatusUpdateRequest(TaskStatus.DONE);

            assertThatThrownBy(() -> service.changeStatus(404L, request))
                    .isInstanceOf(TaskNotFoundException.class);
        }
    }

    // =====================================================================
    //  delete
    // =====================================================================
    @Nested
    @DisplayName("delete()")
    class Delete {

        @Test
        @DisplayName("removes an existing task")
        void removesTask() {
            Task task = create("Delete me");

            service.delete(task.id());

            assertThat(repository.count()).isZero();
            assertThatThrownBy(() -> service.get(task.id())).isInstanceOf(TaskNotFoundException.class);
        }

        @Test
        @DisplayName("throws TaskNotFoundException when the task is already gone")
        void throwsWhenMissing() {
            assertThatThrownBy(() -> service.delete(1L)).isInstanceOf(TaskNotFoundException.class);
        }
    }

    // =====================================================================
    //  stats
    // =====================================================================
    @Nested
    @DisplayName("stats()")
    class Stats {

        @Test
        @DisplayName("an empty store returns zeros but still every enum key")
        void emptyStore() {
            TaskStatsResponse stats = service.stats();

            assertThat(stats.total()).isZero();
            assertThat(stats.overdue()).isZero();
            assertThat(stats.completionRate()).isZero();
            assertThat(stats.byStatus()).containsKeys(TaskStatus.values());
            assertThat(stats.byPriority()).containsKeys(TaskPriority.values());
            assertThat(stats.generatedAt()).isEqualTo(FIXED_NOW);
        }

        @Test
        @DisplayName("counts by status and priority")
        void countsByStatusAndPriority() {
            createWithDueDate("todo", null, TaskStatus.TODO);
            createWithDueDate("done", null, TaskStatus.DONE);
            createWithDueDate("progress", null, TaskStatus.IN_PROGRESS);

            TaskStatsResponse stats = service.stats();

            assertThat(stats.total()).isEqualTo(3);
            assertThat(stats.byStatus()).containsEntry(TaskStatus.TODO, 1L)
                    .containsEntry(TaskStatus.DONE, 1L)
                    .containsEntry(TaskStatus.IN_PROGRESS, 1L)
                    .containsEntry(TaskStatus.ARCHIVED, 0L);
            assertThat(stats.byPriority()).containsEntry(TaskPriority.MEDIUM, 3L);
        }

        @Test
        @DisplayName("counts overdue tasks and ignores closed ones")
        void overdueOnlyForOpenTasks() {
            createWithDueDate("late open", TODAY.minusDays(3), TaskStatus.TODO);
            createWithDueDate("late but done", TODAY.minusDays(3), TaskStatus.DONE);
            createWithDueDate("late but archived", TODAY.minusDays(3), TaskStatus.ARCHIVED);
            createWithDueDate("due today", TODAY, TaskStatus.TODO);
            createWithDueDate("due tomorrow", TODAY.plusDays(1), TaskStatus.TODO);

            assertThat(service.stats().overdue()).isEqualTo(1);
        }

        @Test
        @DisplayName("completion rate is a rounded percentage")
        void completionRate() {
            createWithDueDate("done", null, TaskStatus.DONE);
            createWithDueDate("todo", null, TaskStatus.TODO);
            createWithDueDate("todo2", null, TaskStatus.TODO);

            // 1 of 3 = 33.33... -> rounded to one decimal
            assertThat(service.stats().completionRate()).isEqualTo(33.3);
        }

        @Test
        @DisplayName("completion rate is 100 when everything is done")
        void fullCompletion() {
            createWithDueDate("a", null, TaskStatus.DONE);
            createWithDueDate("b", null, TaskStatus.DONE);

            assertThat(service.stats().completionRate()).isEqualTo(100.0);
        }
    }
}
