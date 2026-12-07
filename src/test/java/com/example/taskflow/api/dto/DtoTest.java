package com.example.taskflow.api.dto;

import com.example.taskflow.domain.Task;
import com.example.taskflow.domain.TaskPriority;
import com.example.taskflow.domain.TaskStatus;
import com.example.taskflow.service.PageResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the response DTOs — the mapping code that runs on every single
 * request, including its null-handling and pagination flags.
 */
class DtoTest {

    private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 7);

    private Task task(TaskStatus status, LocalDate dueDate) {
        return Task.create(1L, "Title", "Desc", status, TaskPriority.HIGH, "Soumili", dueDate, NOW);
    }

    @Test
    @DisplayName("TaskResponse maps every field")
    void taskResponseMapping() {
        TaskResponse response = TaskResponse.from(task(TaskStatus.TODO, TODAY.plusDays(1)), TODAY);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.title()).isEqualTo("Title");
        assertThat(response.description()).isEqualTo("Desc");
        assertThat(response.status()).isEqualTo(TaskStatus.TODO);
        assertThat(response.priority()).isEqualTo(TaskPriority.HIGH);
        assertThat(response.assignee()).isEqualTo("Soumili");
        assertThat(response.dueDate()).isEqualTo(TODAY.plusDays(1));
        assertThat(response.createdAt()).isEqualTo(NOW);
        assertThat(response.allowedNextStatuses()).contains(TaskStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("a task without a due date is never overdue")
    void noDueDateIsNotOverdue() {
        assertThat(TaskResponse.from(task(TaskStatus.TODO, null), TODAY).overdue()).isFalse();
    }

    @Test
    @DisplayName("a future due date is not overdue")
    void futureDateIsNotOverdue() {
        assertThat(TaskResponse.from(task(TaskStatus.TODO, TODAY.plusDays(1)), TODAY).overdue()).isFalse();
    }

    @Test
    @DisplayName("a past due date is overdue while the task is open")
    void pastDateIsOverdue() {
        assertThat(TaskResponse.from(task(TaskStatus.TODO, TODAY.minusDays(1)), TODAY).overdue()).isTrue();
        assertThat(TaskResponse.from(task(TaskStatus.IN_PROGRESS, TODAY.minusDays(1)), TODAY).overdue()).isTrue();
    }

    @Test
    @DisplayName("a closed task with a past due date is not overdue")
    void closedTaskIsNotOverdue() {
        assertThat(TaskResponse.from(task(TaskStatus.DONE, TODAY.minusDays(1)), TODAY).overdue()).isFalse();
        assertThat(TaskResponse.from(task(TaskStatus.ARCHIVED, TODAY.minusDays(1)), TODAY).overdue()).isFalse();
    }

    @Test
    @DisplayName("PageResponse flags first/last correctly for a single page")
    void pageResponseSinglePage() {
        PageResult<String> result = PageResult.of(List.of("a", "b"), 0, 10);

        PageResponse<String> response = PageResponse.of(result, List.of("a", "b"));

        assertThat(response.page()).isZero();
        assertThat(response.first()).isTrue();
        assertThat(response.last()).isTrue();
        assertThat(response.totalPages()).isEqualTo(1);
    }

    @Test
    @DisplayName("PageResponse flags the middle page as neither first nor last")
    void pageResponseMiddlePage() {
        PageResult<String> result = PageResult.of(List.of("a", "b", "c", "d", "e"), 1, 2);

        PageResponse<String> response = PageResponse.of(result, List.of("c", "d"));

        assertThat(response.first()).isFalse();
        assertThat(response.last()).isFalse();
        assertThat(response.totalElements()).isEqualTo(5);
    }

    @Test
    @DisplayName("PageResponse flags the last page")
    void pageResponseLastPage() {
        PageResult<String> result = PageResult.of(List.of("a", "b", "c"), 1, 2);

        PageResponse<String> response = PageResponse.of(result, List.of("c"));

        assertThat(response.first()).isFalse();
        assertThat(response.last()).isTrue();
    }

    @Test
    @DisplayName("ApiError without details produces an empty list, never null")
    void apiErrorWithoutDetails() {
        ApiError error = ApiError.of(404, "Not Found", "missing", "/api/v1/tasks/1");

        assertThat(error.details()).isEmpty();
        assertThat(error.timestamp()).isNotNull();
    }

    @Test
    @DisplayName("ApiError with a null details list is normalised to an empty list")
    void apiErrorWithNullDetails() {
        ApiError error = ApiError.of(400, "Bad Request", "invalid", "/path", null);

        assertThat(error.details()).isEmpty();
    }

    @Test
    @DisplayName("ApiError keeps provided details")
    void apiErrorWithDetails() {
        ApiError error = ApiError.of(400, "Bad Request", "invalid", "/path", List.of("title: required"));

        assertThat(error.details()).containsExactly("title: required");
    }
}
