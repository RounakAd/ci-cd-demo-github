package com.example.taskflow.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Typed configuration, bound from {@code application.yml} (prefix {@code app}).
 *
 * <p>Why not sprinkle {@code @Value("${app.info.name}")} around the code? Because a single
 * typed object:</p>
 * <ul>
 *   <li>fails fast at startup if a value is malformed;</li>
 *   <li>gives IDE autocompletion and "find usages";</li>
 *   <li>can be replaced wholesale in a test with two lines of code.</li>
 * </ul>
 *
 * <p>Registered as a bean by {@code @ConfigurationPropertiesScan} on the application class.
 * Fields are pre-initialised, so the application also works with an empty
 * {@code application.yml} — configuration is an override, not a requirement.</p>
 */
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    /** Metadata exposed by {@code GET /api/v1/meta}. Never null. */
    private final Info info = new Info();

    /** Browser origins allowed to call the API cross-origin. Never null. */
    private final Cors cors = new Cors();

    public Info getInfo() {
        return info;
    }

    public Cors getCors() {
        return cors;
    }

    /**
     * Application metadata.
     */
    public static class Info {

        /** Human readable application name. */
        private String name = "TaskFlow API";

        /** Version shown in the UI footer and in {@code /api/v1/meta}. */
        private String version = "1.0.0";

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getVersion() {
            return version;
        }

        public void setVersion(String version) {
            this.version = version;
        }
    }

    /**
     * Cross-Origin Resource Sharing settings.
     *
     * <p>Only needed when the UI is served from a <b>different</b> origin than the API
     * (for example the nginx container on port 8081, or a dev server on port 3000). When the
     * UI is served by Spring Boot itself, both share one origin and CORS is never consulted.</p>
     *
     * <p>Defaults cover the local development setups documented in the README. In production
     * you should replace them with your real front-end domain — {@code *} with credentials is
     * forbidden by the spec anyway, and a wildcard is a needless risk.</p>
     */
    public static class Cors {

        /** Exact origins allowed to call {@code /api/**}. */
        private List<String> allowedOrigins = List.of(
                "http://localhost:3000",   // `npx serve ui`
                "http://localhost:5173",   // Vite dev server
                "http://localhost:8081",   // nginx UI container (docker compose)
                "http://127.0.0.1:5500"    // VS Code "Live Server"
        );

        public List<String> getAllowedOrigins() {
            return allowedOrigins;
        }

        public void setAllowedOrigins(List<String> allowedOrigins) {
            this.allowedOrigins = allowedOrigins;
        }
    }
}
