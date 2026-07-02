package com.apimonitor.dashboard.repository;

import com.apimonitor.dashboard.entity.RequestMetricEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace.NONE;

/**
 * Tests {@link RequestMetricRepository}'s native {@code date_trunc}
 * bucketing queries against a real, disposable Postgres container.
 *
 * <h2>Why this test exists separately from {@link RequestMetricRepositoryTest}</h2>
 * H2's PostgreSQL compatibility mode (used by the faster, Docker-free
 * tests elsewhere in this module) does not implement {@code date_trunc}
 * with the same semantics -- in some H2 versions it's simply absent. Since
 * these specific queries are deliberately written as Postgres-native SQL
 * (see the javadoc on {@link RequestMetricRepository} for why), the only
 * way to test them faithfully is against the real database engine they
 * target. Testcontainers gives us that without requiring a permanently
 * running local Postgres instance -- the container starts once per test
 * class and is torn down automatically afterward.
 */
@Testcontainers
@SpringBootTest
@AutoConfigureTestDatabase(replace = NONE)
class RequestMetricRepositoryBucketQueryTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("apimonitor_test")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void registerPgProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add("spring.flyway.enabled", () -> "false");
        registry.add("monitor.enabled", () -> "false");
    }

    @Autowired
    private RequestMetricRepository repository;

    @BeforeEach
    void cleanUp() {
        repository.deleteAll();
    }

    @Test
    void countByTimeBucket_groupsRequestsIntoCorrectMinuteBuckets() {
        Instant base = Instant.parse("2026-01-01T10:00:00Z");
        // two requests in the 10:00 minute bucket, one in the 10:01 bucket
        repository.save(metric(base));
        repository.save(metric(base.plusSeconds(30)));
        repository.save(metric(base.plus(1, ChronoUnit.MINUTES)));

        List<Object[]> buckets = repository.countByTimeBucket(base.minusSeconds(1), base.plus(2, ChronoUnit.MINUTES), "minute");

        assertThat(buckets).hasSize(2);
        assertThat(((Number) buckets.get(0)[1]).longValue()).isEqualTo(2L);
        assertThat(((Number) buckets.get(1)[1]).longValue()).isEqualTo(1L);
    }

    @Test
    void averageLatencyByTimeBucket_computesCorrectAverage() {
        Instant base = Instant.parse("2026-01-01T10:00:00Z");
        repository.save(new RequestMetricEntity("/x", "GET", 200, 100L, base));
        repository.save(new RequestMetricEntity("/x", "GET", 200, 300L, base.plusSeconds(10)));

        List<Object[]> buckets = repository.averageLatencyByTimeBucket(base.minusSeconds(1), base.plusSeconds(60), "minute");

        assertThat(buckets).hasSize(1);
        assertThat(((Number) buckets.get(0)[1]).doubleValue()).isEqualTo(200.0);
    }

    @Test
    void errorRateByTimeBucket_computesCorrectFraction() {
        Instant base = Instant.parse("2026-01-01T10:00:00Z");
        repository.save(new RequestMetricEntity("/x", "GET", 200, 100L, base));
        repository.save(new RequestMetricEntity("/x", "GET", 500, 100L, base.plusSeconds(5)));
        repository.save(new RequestMetricEntity("/x", "GET", 200, 100L, base.plusSeconds(10)));
        repository.save(new RequestMetricEntity("/x", "GET", 200, 100L, base.plusSeconds(15)));

        List<Object[]> buckets = repository.errorRateByTimeBucket(base.minusSeconds(1), base.plusSeconds(60), "minute");

        assertThat(buckets).hasSize(1);
        assertThat(((Number) buckets.get(0)[1]).doubleValue()).isEqualTo(0.25);
    }

    @Test
    void countByTimeBucket_withHourBucket_aggregatesAcrossMinutes() {
        Instant base = Instant.parse("2026-01-01T10:00:00Z");
        repository.save(metric(base));
        repository.save(metric(base.plus(45, ChronoUnit.MINUTES)));

        List<Object[]> buckets = repository.countByTimeBucket(base.minusSeconds(1), base.plus(2, ChronoUnit.HOURS), "hour");

        assertThat(buckets).hasSize(1);
        assertThat(((Number) buckets.get(0)[1]).longValue()).isEqualTo(2L);
    }

    private RequestMetricEntity metric(Instant timestamp) {
        return new RequestMetricEntity("/test", "GET", 200, 50L, timestamp);
    }
}
