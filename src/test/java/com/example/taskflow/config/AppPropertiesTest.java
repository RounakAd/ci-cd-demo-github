package com.example.taskflow.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the configuration binding itself.
 *
 * <p>{@link ApplicationContextRunner} starts a tiny context just for the
 * {@code @ConfigurationProperties} class — no web server, no Tomcat, a few
 * hundred milliseconds. It is the standard way to test both the defaults and
 * the override behaviour, which a full {@code @SpringBootTest} cannot isolate.</p>
 */
class AppPropertiesTest {

    @Configuration
    @EnableConfigurationProperties(AppProperties.class)
    static class TestConfig {
    }

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfig.class);

    @Test
    @DisplayName("defaults are used when nothing is configured")
    void defaults() {
        runner.run(context -> {
            AppProperties properties = context.getBean(AppProperties.class);

            assertThat(properties.getInfo().getName()).isEqualTo("TaskFlow API");
            assertThat(properties.getInfo().getVersion()).isEqualTo("1.0.0");
            assertThat(properties.getCors().getAllowedOrigins())
                    .contains("http://localhost:3000", "http://localhost:8081");
        });
    }

    @Test
    @DisplayName("values from the environment override the defaults")
    void overrides() {
        runner.withPropertyValues(
                        "app.info.name=Custom API",
                        "app.info.version=9.9.9",
                        "app.cors.allowed-origins[0]=https://app.example.com")
                .run(context -> {
                    AppProperties properties = context.getBean(AppProperties.class);

                    assertThat(properties.getInfo().getName()).isEqualTo("Custom API");
                    assertThat(properties.getInfo().getVersion()).isEqualTo("9.9.9");
                    assertThat(properties.getCors().getAllowedOrigins())
                            .containsExactly("https://app.example.com");
                });
    }

    @Test
    @DisplayName("setters are usable, so tests can build a custom instance directly")
    void settersWork() {
        AppProperties properties = new AppProperties();
        properties.getInfo().setName("Direct");
        properties.getInfo().setVersion("0.0.1");
        properties.getCors().setAllowedOrigins(java.util.List.of("http://x"));

        assertThat(properties.getInfo().getName()).isEqualTo("Direct");
        assertThat(properties.getInfo().getVersion()).isEqualTo("0.0.1");
        assertThat(properties.getCors().getAllowedOrigins()).containsExactly("http://x");
    }
}
