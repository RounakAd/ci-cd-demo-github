package com.example.taskflow.api;

import com.example.taskflow.api.dto.ApiError;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests the defensive branches of {@link GlobalExceptionHandler}.
 *
 * <p>Most handlers are exercised through real controller requests in
 * {@link TaskControllerTest} and {@link com.example.taskflow.integration.TaskApiIntegrationTest}.
 * Two of them cannot be reached that way, which is why this test builds a tiny standalone
 * MockMvc and calls the handler methods directly:</p>
 *
 * <ul>
 *   <li>the generic {@code Exception} handler needs a controller that deliberately throws;</li>
 *   <li>the 405 handler has a {@code null} guard for the supported-method list that Spring
 *       always fills in for a real request, so only a hand-built exception reaches it.</li>
 * </ul>
 *
 * <p>The behaviours asserted here are security requirements, not cosmetics: the client must
 * receive a generic message (never the exception text) and the correct status code, so
 * monitoring and alerting see the failure.</p>
 */
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    /** A controller that always fails — exists only for this test. */
    @RestController
    static class ExplodingController {

        @GetMapping(value = "/boom", produces = MediaType.APPLICATION_JSON_VALUE)
        public String boom() {
            throw new IllegalStateException("internal detail that must not leak");
        }
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ExplodingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("an unexpected exception becomes a generic 500")
    void unexpectedExceptionBecomes500() throws Exception {
        mockMvc.perform(get("/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.error").value("Internal Server Error"))
                .andExpect(jsonPath("$.path").value("/boom"))
                .andExpect(jsonPath("$.details").isEmpty())
                // The internal message must never reach the client.
                .andExpect(jsonPath("$.message", containsString("Unexpected server error")));
    }

    @Test
    @DisplayName("405 without a supported-method list still returns a well-formed ApiError")
    void methodNotSupportedWithoutSupportedMethods() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        MockHttpServletRequest request = new MockHttpServletRequest("PATCH", "/api/v1/tasks");

        // The single-argument constructor leaves getSupportedHttpMethods() null. A real
        // request always populates it, so this is the one branch HTTP tests cannot cover.
        ResponseEntity<ApiError> response = handler.handleMethodNotSupported(
                new HttpRequestMethodNotSupportedException("PATCH"), request);

        ApiError body = response.getBody();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(body).isNotNull();
        assertThat(body.status()).isEqualTo(405);
        assertThat(body.error()).isEqualTo("Method Not Allowed");
        assertThat(body.path()).isEqualTo("/api/v1/tasks");
        // No supported methods -> no "allowed: ..." hint, but still a valid list, never null.
        assertThat(body.details()).isEmpty();
        assertThat(body.message()).contains("PATCH").contains("not supported");
    }
}
