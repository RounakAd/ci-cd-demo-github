package com.example.taskflow.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC customisation — currently only CORS.
 *
 * <p>Browsers block JavaScript from calling a different origin unless the server opts in via
 * {@code Access-Control-Allow-*}. Because this project can serve the UI in two different ways,
 * both cases must work:</p>
 *
 * <ol>
 *   <li><b>Same origin</b> (UI served by Spring Boot at :8080): no preflight, CORS unused.</li>
 *   <li><b>Different origin</b> (UI in nginx at :8081, or a dev server at :3000): the browser
 *       sends an {@code OPTIONS} preflight; this configuration answers it.</li>
 * </ol>
 *
 * <p>Origins come from {@code app.cors.allowed-origins} in {@code application.yml} so they can
 * differ per environment without recompiling.</p>
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AppProperties properties;

    public WebConfig(AppProperties properties) {
        this.properties = properties;
    }

    /**
     * Registers the CORS rules for the API namespace only.
     *
     * <p>Scope note: {@code /api/**} rather than {@code /**} keeps the static UI files out of the
     * CORS policy. Only the API is meant to be called cross-origin.</p>
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        String[] origins = properties.getCors().getAllowedOrigins().toArray(new String[0]);

        registry.addMapping("/api/**")
                .allowedOrigins(origins)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                // No cookies/session are used, so credentials stay off: simpler and safer.
                .allowCredentials(false)
                // Cache the preflight result for an hour to save round trips.
                .maxAge(3600);
    }
}
