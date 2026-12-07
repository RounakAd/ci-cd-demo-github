package com.example.taskflow.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Plain Spring {@code @Configuration} class for beans that have no auto-configuration.
 */
@Configuration
public class ApplicationConfig {

    /**
     * A {@link Clock} bean instead of {@code Instant.now()} / {@code LocalDate.now()} calls.
     *
     * <p>This is a small trick with a big payoff for testability: tests can inject
     * {@code Clock.fixed(...)} and assert exact timestamps and overdue calculations, with no
     * sleeping and no mocking of static methods. It also makes the "what time is it" dependency
     * explicit rather than hidden inside the service.</p>
     *
     * <p>{@code Clock.systemUTC()} is used so timestamps are timezone-independent; a container
     * running in UTC and a laptop in IST therefore produce identical values.</p>
     *
     * @return the system clock in UTC
     */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
