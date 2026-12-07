package com.example.taskflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point of the TaskFlow API.
 *
 * <p>{@code @SpringBootApplication} is a convenience annotation that combines three things:</p>
 * <ul>
 *   <li>{@code @Configuration} – this class can declare beans;</li>
 *   <li>{@code @EnableAutoConfiguration} – Spring Boot configures Tomcat, Jackson, Actuator ...
 *       based on the jars found on the classpath (no XML, no manual wiring);</li>
 *   <li>{@code @ComponentScan} – everything under {@code com.example.taskflow} is scanned for
 *       {@code @Component}, {@code @Service}, {@code @RestController}, ...</li>
 * </ul>
 *
 * <p>{@code @ConfigurationPropertiesScan} tells Spring Boot to look for classes annotated with
 * {@code @ConfigurationProperties} (here: {@link com.example.taskflow.config.AppProperties}) and
 * register them as beans, so they can be injected anywhere.</p>
 *
 * <p>This class is intentionally tiny: an application class should only start the application,
 * never contain business logic. The CI/CD pipeline excludes it from the coverage gate because
 * {@code main(...)} can only be "covered" by booting a real server.</p>
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class TaskFlowApplication {

    /**
     * Boots the embedded web server (Tomcat) on {@code server.port} (8080 by default).
     *
     * @param args optional command line arguments, e.g. {@code --server.port=9090}
     */
    public static void main(String[] args) {
        SpringApplication.run(TaskFlowApplication.class, args);
    }
}
