package com.example.taskflow.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.JsonNode;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end tests against a real, running server on a random port.
 *
 * <p>This is the highest-fidelity test in the project: a real Tomcat, real JSON
 * serialisation, real HTTP, real validation and the real in-memory store. It is
 * what proves the layers work <b>together</b>; the unit and slice tests prove
 * each layer works on its own.</p>
 *
 * <p>{@code RANDOM_PORT} avoids clashing with anything already on 8080, which
 * matters on a developer laptop and on a shared CI runner.</p>
 *
 * <p>{@code app.seed-data=false} plus {@link #cleanStore()} keeps every test
 * independent even though they share one application context.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"app.seed-data=false"})
// Boot 4 no longer creates a TestRestTemplate bean for @SpringBootTest; this
// annotation opts back in for tests that want a real HTTP client.
@AutoConfigureTestRestTemplate
class TaskApiIntegrationTest {

    @Autowired
    private TestRestTemplate rest;

    /**
     * Deletes every task before each test so assertions can use exact numbers.
     * The store is a singleton inside the JVM, so tests would otherwise see each
     * other's data.
     */
    @BeforeEach
    void cleanStore() {
        JsonNode page = rest.getForObject("/api/v1/tasks?size=100", JsonNode.class);
        for (JsonNode task : page.get("content")) {
            rest.delete("/api/v1/tasks/" + task.get("id").asLong());
        }
    }

    /** Small helper for JSON POST/PUT/PATCH calls. */
    private ResponseEntity<JsonNode> send(HttpMethod method, String url, String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return rest.exchange(url, method, new HttpEntity<>(body, headers), JsonNode.class);
    }

    // ==================================================================
    //  The full happy path
    // ==================================================================
    @Test
    @DisplayName("create -> read -> update -> transition -> stats -> delete")
    void fullLifecycle() {
        // 1. Create
        ResponseEntity<JsonNode> created = send(HttpMethod.POST, "/api/v1/tasks",
                """
                {"title":"Ship the release","description":"Tag and publish","priority":"HIGH","assignee":"Soumili"}
                """);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getHeaders().getLocation()).isNotNull();
        long id = created.getBody().get("id").asLong();
        assertThat(created.getBody().get("status").asText()).isEqualTo("TODO");
        assertThat(created.getBody().get("priority").asText()).isEqualTo("HIGH");

        // 2. Read it back
        JsonNode fetched = rest.getForObject("/api/v1/tasks/" + id, JsonNode.class);
        assertThat(fetched.get("title").asText()).isEqualTo("Ship the release");

        // 3. It appears in the list
        JsonNode list = rest.getForObject("/api/v1/tasks", JsonNode.class);
        assertThat(list.get("totalElements").asInt()).isEqualTo(1);
        assertThat(list.get("content").get(0).get("id").asLong()).isEqualTo(id);

        // 4. Replace the editable fields (PUT)
        ResponseEntity<JsonNode> replaced = send(HttpMethod.PUT, "/api/v1/tasks/" + id,
                """
                {"title":"Ship v1.0.0","description":"Tag and publish","priority":"CRITICAL"}
                """);
        assertThat(replaced.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(replaced.getBody().get("title").asText()).isEqualTo("Ship v1.0.0");
        assertThat(replaced.getBody().get("priority").asText()).isEqualTo("CRITICAL");
        // PUT does not touch the status.
        assertThat(replaced.getBody().get("status").asText()).isEqualTo("TODO");

        // 5. Move it through the lifecycle (PATCH)
        ResponseEntity<JsonNode> inProgress = send(HttpMethod.PATCH, "/api/v1/tasks/" + id + "/status",
                "{\"status\":\"IN_PROGRESS\"}");
        assertThat(inProgress.getBody().get("status").asText()).isEqualTo("IN_PROGRESS");

        ResponseEntity<JsonNode> done = send(HttpMethod.PATCH, "/api/v1/tasks/" + id + "/status",
                "{\"status\":\"DONE\"}");
        assertThat(done.getBody().get("status").asText()).isEqualTo("DONE");
        assertThat(done.getBody().get("allowedNextStatuses").toString()).contains("ARCHIVED");

        // 6. Stats reflect the change
        JsonNode stats = rest.getForObject("/api/v1/tasks/stats", JsonNode.class);
        assertThat(stats.get("total").asInt()).isEqualTo(1);
        assertThat(stats.get("byStatus").get("DONE").asInt()).isEqualTo(1);
        assertThat(stats.get("completionRate").asDouble()).isEqualTo(100.0);

        // 7. Delete
        ResponseEntity<Void> deleted = rest.exchange("/api/v1/tasks/" + id, HttpMethod.DELETE,
                HttpEntity.EMPTY, Void.class);
        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        // 8. And it is really gone
        ResponseEntity<JsonNode> missing = rest.getForEntity("/api/v1/tasks/" + id, JsonNode.class);
        assertThat(missing.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(missing.getBody().get("status").asInt()).isEqualTo(404);
    }

    // ==================================================================
    //  Filtering and pagination over real HTTP
    // ==================================================================
    @Test
    @DisplayName("filters and pagination work end to end")
    void filteringAndPagination() {
        for (int i = 1; i <= 5; i++) {
            send(HttpMethod.POST, "/api/v1/tasks",
                    "{\"title\":\"Task " + i + "\",\"priority\":\"" + (i % 2 == 0 ? "HIGH" : "LOW") + "\"}");
        }

        JsonNode firstPage = rest.getForObject("/api/v1/tasks?size=2&page=0", JsonNode.class);
        assertThat(firstPage.get("content")).hasSize(2);
        assertThat(firstPage.get("totalPages").asInt()).isEqualTo(3);
        assertThat(firstPage.get("first").asBoolean()).isTrue();

        JsonNode lastPage = rest.getForObject("/api/v1/tasks?size=2&page=2", JsonNode.class);
        assertThat(lastPage.get("content")).hasSize(1);
        assertThat(lastPage.get("last").asBoolean()).isTrue();

        JsonNode highPriority = rest.getForObject("/api/v1/tasks?priority=HIGH", JsonNode.class);
        assertThat(highPriority.get("totalElements").asInt()).isEqualTo(2);

        // Note: no spaces in the query value - TestRestTemplate would encode them twice.
        JsonNode search = rest.getForObject("/api/v1/tasks?q=4", JsonNode.class);
        assertThat(search.get("totalElements").asInt()).isEqualTo(1);
        assertThat(search.get("content").get(0).get("title").asText()).isEqualTo("Task 4");
    }

    // ==================================================================
    //  Error contract
    // ==================================================================
    @Test
    @DisplayName("a blank title returns 400 with field-level details")
    void validationError() {
        ResponseEntity<JsonNode> response = send(HttpMethod.POST, "/api/v1/tasks", "{\"title\":\"\"}");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("details").get(0).asText()).contains("title");
        assertThat(response.getBody().get("path").asText()).isEqualTo("/api/v1/tasks");
    }

    @Test
    @DisplayName("an illegal transition returns 409 with the allowed targets")
    void illegalTransition() {
        ResponseEntity<JsonNode> created = send(HttpMethod.POST, "/api/v1/tasks", "{\"title\":\"Archived task\"}");
        long id = created.getBody().get("id").asLong();

        send(HttpMethod.PATCH, "/api/v1/tasks/" + id + "/status", "{\"status\":\"ARCHIVED\"}");
        ResponseEntity<JsonNode> conflict = send(HttpMethod.PATCH, "/api/v1/tasks/" + id + "/status",
                "{\"status\":\"TODO\"}");

        assertThat(conflict.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(conflict.getBody().get("message").asText()).contains("ARCHIVED");
    }

    @Test
    @DisplayName("unknown ids return 404 for every verb")
    void notFoundForEveryVerb() {
        assertThat(rest.getForEntity("/api/v1/tasks/9999", JsonNode.class).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(send(HttpMethod.PUT, "/api/v1/tasks/9999", "{\"title\":\"x\"}").getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(send(HttpMethod.PATCH, "/api/v1/tasks/9999/status", "{\"status\":\"DONE\"}").getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(rest.exchange("/api/v1/tasks/9999", HttpMethod.DELETE, HttpEntity.EMPTY, Void.class)
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("an unknown URL returns 404, not 500")
    void unknownUrlReturns404() {
        ResponseEntity<JsonNode> response = rest.getForEntity("/api/v1/nope", JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().get("message").asText()).contains("/api/v1/nope");
    }

    @Test
    @DisplayName("a wrong HTTP verb returns 405 with an Allow header")
    void wrongMethodReturns405() {
        ResponseEntity<JsonNode> response = rest.exchange("/api/v1/tasks", HttpMethod.PATCH,
                HttpEntity.EMPTY, JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(response.getHeaders().getAllow()).isNotEmpty();
    }

    @Test
    @DisplayName("a non-JSON body returns 415")
    void wrongContentTypeReturns415() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.TEXT_PLAIN);
        ResponseEntity<JsonNode> response = rest.exchange("/api/v1/tasks", HttpMethod.POST,
                new HttpEntity<>("plain text", headers), JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    // ==================================================================
    //  Operational endpoints and CORS
    // ==================================================================
    @Test
    @DisplayName("actuator health and /api/v1/meta answer as expected")
    void operationalEndpoints() {
        JsonNode health = rest.getForObject("/actuator/health", JsonNode.class);
        assertThat(health.get("status").asText()).isEqualTo("UP");

        JsonNode meta = rest.getForObject("/api/v1/meta", JsonNode.class);
        assertThat(meta.get("application").asText()).isEqualTo("TaskFlow API");
        assertThat(meta.get("version").asText()).isEqualTo("1.0.0");
    }

    @Test
    @DisplayName("CORS preflight is answered for a configured origin")
    void corsPreflight() {
        HttpHeaders headers = new HttpHeaders();
        headers.setOrigin("http://localhost:3000");
        headers.setAccessControlRequestMethod(HttpMethod.POST);

        ResponseEntity<String> response = rest.exchange("/api/v1/tasks", HttpMethod.OPTIONS,
                new HttpEntity<>(headers), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getAccessControlAllowOrigin()).isEqualTo("http://localhost:3000");
    }

    @Test
    @DisplayName("the bundled UI is served at / when the jar contains the ui folder")
    void bundledUiIsServed() {
        ResponseEntity<String> index = rest.getForEntity("/", String.class);

        assertThat(index.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(index.getBody()).contains("TaskFlow");
    }
}
