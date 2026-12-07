package com.example.taskflow;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Context smoke test.
 *
 * <p>This single test catches the most common Spring failure mode: a missing bean,
 * a duplicated bean, a broken {@code @ConfigurationProperties} class or a typo in
 * {@code application.yml}. If the context cannot start, nothing else matters, so
 * this test runs first in practice.</p>
 *
 * <p>{@code app.seed-data=false} keeps the test independent of the demo data: the
 * assertions here would otherwise depend on how many sample tasks the seeder adds.</p>
 */
@SpringBootTest(properties = {"app.seed-data=false"})
class TaskFlowApplicationTests {

    @Test
    void contextLoads() {
        // Reaching this line means every bean was created and wired successfully.
        assertThat(true).isTrue();
    }
}
