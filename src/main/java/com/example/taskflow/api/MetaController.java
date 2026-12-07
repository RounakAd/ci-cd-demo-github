package com.example.taskflow.api;

import com.example.taskflow.config.AppProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.util.Map;

/**
 * Small "who am I" endpoint used by humans and by CI.
 *
 * <p><b>GET /api/v1/meta</b> returns the application name, version, runtime version and uptime.
 * The GitHub Actions smoke-test job calls this endpoint after starting the freshly built jar,
 * which proves the artifact is not just built but actually boots and serves traffic.</p>
 *
 * <p>Values come from {@code application.yml} via {@link AppProperties}, so bumping the version
 * in one place updates the API, the UI and the Docker labels.</p>
 */
@RestController
@RequestMapping("/api/v1/meta")
public class MetaController {

    private final AppProperties properties;

    public MetaController(AppProperties properties) {
        this.properties = properties;
    }

    /**
     * @return a small JSON document describing the running instance
     */
    @GetMapping
    public Map<String, Object> meta() {
        return Map.of(
                "application", properties.getInfo().getName(),
                "version", properties.getInfo().getVersion(),
                "javaVersion", System.getProperty("java.version"),
                "uptimeSeconds", ManagementFactory.getRuntimeMXBean().getUptime() / 1000,
                "timestamp", Instant.now().toString()
        );
    }
}
