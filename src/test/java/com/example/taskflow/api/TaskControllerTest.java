package com.example.taskflow.api;

import com.example.taskflow.api.dto.TaskCreateRequest;
import com.example.taskflow.api.dto.TaskResponse;
import com.example.taskflow.api.dto.TaskStatsResponse;
import com.example.taskflow.api.dto.TaskStatusUpdateRequest;
import com.example.taskflow.api.dto.TaskUpdateRequest;
import com.example.taskflow.config.AppProperties;
import com.example.taskflow.domain.Task;
import com.example.taskflow.domain.TaskPriority;
import com.example.taskflow.domain.TaskStatus;
import com.example.taskflow.exception.InvalidTaskStateException;
import com.example.taskflow.exception.TaskNotFoundException;
import com.example.taskflow.service.PageResult;
import com.example.taskflow.service.TaskService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web layer tests for {@link TaskController} and {@link MetaController}.
 *
 * <p>{@code @WebMvcTest} starts a *slice* of the application: only the web layer
 * (controllers, {@code @RestControllerAdvice}, Jackson, validation) and nothing else.
 * {@link TaskService} is replaced by a Mockito mock, so these tests assert the HTTP
 * contract — status codes, headers, JSON shape, error bodies — without touching the
 * business logic. That is the whole point: a failure here means "the API contract
 * changed", a failure in {@code TaskServiceTest} means "the logic changed".</p>
 *
 * <p>The clock is fixed so {@code overdue} is deterministic.</p>
 */
@WebMvcTest(controllers = {TaskController.class, MetaController.class})
@EnableConfigurationProperties(AppProperties.class)
@Import(TaskControllerTest.FixedClockConfig.class)
class TaskControllerTest {

    private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 7);

    /** Fixed clock so "today" never changes between runs. */
    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TaskService taskService;

    // ------------------------------------------------------------------
    // Test fixtures
    // ------------------------------------------------------------------
    private Task task(Long id, String title, TaskStatus status, TaskPriority priority, LocalDate dueDate) {
        return Task.create(id, title, "description", status, priority, "Soumili", dueDate, NOW);
    }

    private TaskStatsResponse stats() {
        Map<TaskStatus, Long> byStatus = new EnumMap<>(TaskStatus.class);
        byStatus.put(TaskStatus.TODO, 2L);
        byStatus.put(TaskStatus.IN_PROGRESS, 1L);
        byStatus.put(TaskStatus.DONE, 1L);
        byStatus.put(TaskStatus.ARCHIVED, 0L);

        Map<TaskPriority, Long> byPriority = new EnumMap<>(TaskPriority.class);
        byPriority.put(TaskPriority.LOW, 1L);
        byPriority.put(TaskPriority.MEDIUM, 2L);
        byPriority.put(TaskPriority.HIGH, 1L);
        byPriority.put(TaskPriority.CRITICAL, 0L);

        return new TaskStatsResponse(4L, byStatus, byPriority, 1L, 25.0, NOW);
    }

    // ==================================================================
    //  GET /api/v1/tasks
    // ==================================================================
    @Test
    @DisplayName("GET /tasks returns a paginated envelope")
    void listReturnsPage() throws Exception {
        PageResult<Task> page = PageResult.of(
                List.of(task(1L, "First", TaskStatus.TODO, TaskPriority.HIGH, TODAY.plusDays(2))), 0, 10);
        given(taskService.search(isNull(), isNull(), isNull(), eq(0), eq(10))).willReturn(page);

        mockMvc.perform(get("/api/v1/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].title").value("First"))
                .andExpect(jsonPath("$.content[0].status").value("TODO"))
                .andExpect(jsonPath("$.content[0].priority").value("HIGH"))
                .andExpect(jsonPath("$.content[0].overdue").value(false))
                .andExpect(jsonPath("$.content[0].allowedNextStatuses").isArray())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    @DisplayName("GET /tasks forwards every filter to the service")
    void listForwardsFilters() throws Exception {
        given(taskService.search(any(), any(), any(), anyInt(), anyInt()))
                .willReturn(PageResult.of(List.of(), 1, 5));

        mockMvc.perform(get("/api/v1/tasks")
                        .param("status", "TODO")
                        .param("priority", "HIGH")
                        .param("q", "deploy")
                        .param("page", "1")
                        .param("size", "5"))
                .andExpect(status().isOk());

        verify(taskService).search(TaskStatus.TODO, TaskPriority.HIGH, "deploy", 1, 5);
    }

    @Test
    @DisplayName("GET /tasks marks a past-due open task as overdue")
    void listFlagsOverdueTasks() throws Exception {
        PageResult<Task> page = PageResult.of(
                List.of(task(1L, "Late", TaskStatus.TODO, TaskPriority.HIGH, TODAY.minusDays(2))), 0, 10);
        given(taskService.search(any(), any(), any(), anyInt(), anyInt())).willReturn(page);

        mockMvc.perform(get("/api/v1/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].overdue").value(true));
    }

    @Test
    @DisplayName("GET /tasks?page=-1 is rejected with 400")
    void listRejectsNegativePage() throws Exception {
        mockMvc.perform(get("/api/v1/tasks").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details[0]", containsString("page")));
    }

    @Test
    @DisplayName("GET /tasks?size=500 is rejected with 400 (server protection)")
    void listRejectsHugeSize() throws Exception {
        mockMvc.perform(get("/api/v1/tasks").param("size", "500"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0]", containsString("size")));
    }

    @Test
    @DisplayName("GET /tasks?status=UNKNOWN is rejected with 400")
    void listRejectsUnknownStatus() throws Exception {
        mockMvc.perform(get("/api/v1/tasks").param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("status")));
    }

    // ==================================================================
    //  GET /api/v1/tasks/{id}
    // ==================================================================
    @Test
    @DisplayName("GET /tasks/{id} returns the task")
    void getByIdReturnsTask() throws Exception {
        given(taskService.get(7L)).willReturn(task(7L, "Seventh", TaskStatus.IN_PROGRESS, TaskPriority.LOW, null));

        mockMvc.perform(get("/api/v1/tasks/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.title").value("Seventh"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    @DisplayName("GET /tasks/{id} returns 404 when the service says it is missing")
    void getByIdReturns404() throws Exception {
        given(taskService.get(99L)).willThrow(new TaskNotFoundException(99L));

        mockMvc.perform(get("/api/v1/tasks/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message", containsString("99")))
                .andExpect(jsonPath("$.path").value("/api/v1/tasks/99"));
    }

    @Test
    @DisplayName("GET /tasks/abc returns 400, not 500")
    void getByIdRejectsNonNumericId() throws Exception {
        mockMvc.perform(get("/api/v1/tasks/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("abc")));
    }

    // ==================================================================
    //  POST /api/v1/tasks
    // ==================================================================
    @Test
    @DisplayName("POST /tasks returns 201 with a Location header")
    void createReturns201() throws Exception {
        given(taskService.create(any(TaskCreateRequest.class)))
                .willReturn(task(5L, "New task", TaskStatus.TODO, TaskPriority.HIGH, null));

        mockMvc.perform(post("/api/v1/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"New task","description":"d","priority":"HIGH","assignee":"Soumili"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/tasks/5")))
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.status").value("TODO"));
    }

    @Test
    @DisplayName("POST /tasks with a blank title returns 400 with field details")
    void createRejectsBlankTitle() throws Exception {
        mockMvc.perform(post("/api/v1/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0]", containsString("title")));
    }

    @Test
    @DisplayName("POST /tasks with a title longer than 120 chars returns 400")
    void createRejectsLongTitle() throws Exception {
        String longTitle = "x".repeat(121);

        mockMvc.perform(post("/api/v1/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + longTitle + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0]", containsString("120")));
    }

    @Test
    @DisplayName("POST /tasks with a past due date returns 400")
    void createRejectsPastDueDate() throws Exception {
        mockMvc.perform(post("/api/v1/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Late\",\"dueDate\":\"2020-01-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0]", containsString("dueDate")));
    }

    @Test
    @DisplayName("POST /tasks with malformed JSON returns 400")
    void createRejectsMalformedJson() throws Exception {
        mockMvc.perform(post("/api/v1/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Malformed")));
    }

    @Test
    @DisplayName("POST /tasks with an unknown enum value returns 400")
    void createRejectsUnknownPriority() throws Exception {
        mockMvc.perform(post("/api/v1/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"x\",\"priority\":\"URGENT\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Malformed")));
    }

    // ==================================================================
    //  PUT /api/v1/tasks/{id}
    // ==================================================================
    @Test
    @DisplayName("PUT /tasks/{id} returns the replaced task")
    void replaceReturnsTask() throws Exception {
        given(taskService.replace(eq(3L), any(TaskUpdateRequest.class)))
                .willReturn(task(3L, "Replaced", TaskStatus.TODO, TaskPriority.LOW, null));

        mockMvc.perform(put("/api/v1/tasks/3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Replaced\",\"priority\":\"LOW\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Replaced"))
                .andExpect(jsonPath("$.priority").value("LOW"));
    }

    @Test
    @DisplayName("PUT /tasks/{id} without a title returns 400")
    void replaceRequiresTitle() throws Exception {
        mockMvc.perform(put("/api/v1/tasks/3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"no title\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0]", containsString("title")));
    }

    @Test
    @DisplayName("PUT /tasks/{id} returns 404 for an unknown task")
    void replaceReturns404() throws Exception {
        given(taskService.replace(eq(99L), any(TaskUpdateRequest.class)))
                .willThrow(new TaskNotFoundException(99L));

        mockMvc.perform(put("/api/v1/tasks/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"x\"}"))
                .andExpect(status().isNotFound());
    }

    // ==================================================================
    //  PATCH /api/v1/tasks/{id}/status
    // ==================================================================
    @Test
    @DisplayName("PATCH /tasks/{id}/status returns the moved task")
    void changeStatusReturnsTask() throws Exception {
        given(taskService.changeStatus(eq(2L), any(TaskStatusUpdateRequest.class)))
                .willReturn(task(2L, "Moved", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, null));

        mockMvc.perform(patch("/api/v1/tasks/2/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    @DisplayName("PATCH /tasks/{id}/status without a status returns 400")
    void changeStatusRequiresStatus() throws Exception {
        mockMvc.perform(patch("/api/v1/tasks/2/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0]", containsString("status")));
    }

    @Test
    @DisplayName("PATCH /tasks/{id}/status returns 409 for an illegal transition")
    void changeStatusReturns409() throws Exception {
        given(taskService.changeStatus(eq(2L), any(TaskStatusUpdateRequest.class)))
                .willThrow(new InvalidTaskStateException(TaskStatus.DONE, TaskStatus.TODO,
                        Set.of(TaskStatus.IN_PROGRESS, TaskStatus.ARCHIVED)));

        mockMvc.perform(patch("/api/v1/tasks/2/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"TODO\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.details[0]", containsString("IN_PROGRESS")));
    }

    // ==================================================================
    //  DELETE /api/v1/tasks/{id}
    // ==================================================================
    @Test
    @DisplayName("DELETE /tasks/{id} returns 204 with an empty body")
    void deleteReturns204() throws Exception {
        mockMvc.perform(delete("/api/v1/tasks/1"))
                .andExpect(status().isNoContent())
                .andExpect(header().doesNotExist("Content-Type"));

        verify(taskService).delete(1L);
    }

    @Test
    @DisplayName("DELETE /tasks/{id} returns 404 for an unknown task")
    void deleteReturns404() throws Exception {
        willThrow(new TaskNotFoundException(42L)).given(taskService).delete(42L);

        mockMvc.perform(delete("/api/v1/tasks/42"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsString("42")));
    }

    // ==================================================================
    //  GET /api/v1/tasks/stats
    // ==================================================================
    @Test
    @DisplayName("GET /tasks/stats returns aggregates")
    void statsReturnsAggregates() throws Exception {
        given(taskService.stats()).willReturn(stats());

        mockMvc.perform(get("/api/v1/tasks/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.byStatus.TODO").value(2))
                .andExpect(jsonPath("$.byStatus.IN_PROGRESS").value(1))
                .andExpect(jsonPath("$.byStatus.DONE").value(1))
                .andExpect(jsonPath("$.byStatus.ARCHIVED").value(0))
                .andExpect(jsonPath("$.byPriority.CRITICAL").value(0))
                .andExpect(jsonPath("$.overdue").value(1))
                .andExpect(jsonPath("$.completionRate").value(25.0));
    }

    @Test
    @DisplayName("/stats is not swallowed by the /{id} mapping")
    void statsIsNotTreatedAsAnId() throws Exception {
        given(taskService.stats()).willReturn(stats());

        // If the literal mapping did not win, this would be a 400 (Long conversion).
        mockMvc.perform(get("/api/v1/tasks/stats")).andExpect(status().isOk());
    }

    // ==================================================================
    //  CORS (WebConfig)
    // ==================================================================
    @Test
    @DisplayName("CORS preflight from an allowed origin succeeds")
    void corsPreflightAllowed() throws Exception {
        mockMvc.perform(options("/api/v1/tasks")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
    }

    @Test
    @DisplayName("CORS preflight from an unknown origin is rejected")
    void corsPreflightRejected() throws Exception {
        mockMvc.perform(options("/api/v1/tasks")
                        .header("Origin", "http://evil.example.com")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    // ==================================================================
    //  GET /api/v1/meta
    // ==================================================================
    @Test
    @DisplayName("GET /meta exposes the application metadata")
    void metaReturnsApplicationInfo() throws Exception {
        mockMvc.perform(get("/api/v1/meta"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.application").value("TaskFlow API"))
                .andExpect(jsonPath("$.version").value("1.0.0"))
                .andExpect(jsonPath("$.javaVersion").isNotEmpty())
                .andExpect(jsonPath("$.uptimeSeconds").isNumber());
    }
}
