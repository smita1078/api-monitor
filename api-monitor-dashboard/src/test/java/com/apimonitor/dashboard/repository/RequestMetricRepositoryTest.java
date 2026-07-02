package com.apimonitor.dashboard.repository;

import com.apimonitor.dashboard.entity.RequestMetricEntity;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers the simple Spring-Data-derived query methods against H2, which is
 * fast and needs no Docker. The Postgres-specific native bucketing queries
 * are deliberately NOT tested here -- see
 * {@link RequestMetricRepositoryBucketQueryTest} for those, which run
 * against a real Postgres via Testcontainers because H2's PostgreSQL
 * compatibility mode does not implement {@code date_trunc}.
 */
@DataJpaTest
@ActiveProfiles("test")
class RequestMetricRepositoryTest {

    @org.springframework.beans.factory.annotation.Autowired
    private RequestMetricRepository repository;

    @Test
    void findByTimestampBetween_returnsOnlyMetricsInRange() {
        Instant now = Instant.now();
        repository.save(metric("/in-range", now));
        repository.save(metric("/out-of-range", now.minus(2, ChronoUnit.HOURS)));

        List<RequestMetricEntity> results = repository.findByTimestampBetween(now.minusSeconds(60), now.plusSeconds(60));

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getEndpoint()).isEqualTo("/in-range");
    }

    @Test
    void findByTimestampBetween_paginated_respectsPageSize() {
        Instant now = Instant.now();
        for (int i = 0; i < 25; i++) {
            repository.save(metric("/users", now));
        }

        var page = repository.findByTimestampBetween(now.minusSeconds(60), now.plusSeconds(60), PageRequest.of(0, 10));

        assertThat(page.getContent()).hasSize(10);
        assertThat(page.getTotalElements()).isEqualTo(25);
    }

    @Test
    void countByTimestampBetween_countsCorrectly() {
        Instant now = Instant.now();
        repository.save(metric("/a", now));
        repository.save(metric("/b", now));
        repository.save(metric("/c", now.minus(1, ChronoUnit.DAYS)));

        long count = repository.countByTimestampBetween(now.minusSeconds(60), now.plusSeconds(60));

        assertThat(count).isEqualTo(2);
    }

    @Test
    void deleteByTimestampBefore_removesOnlyOldRows() {
        Instant now = Instant.now();
        repository.save(metric("/old", now.minus(10, ChronoUnit.DAYS)));
        repository.save(metric("/recent", now));

        repository.deleteByTimestampBefore(now.minus(1, ChronoUnit.DAYS));

        List<RequestMetricEntity> remaining = repository.findAll();
        assertThat(remaining).hasSize(1);
        assertThat(remaining.get(0).getEndpoint()).isEqualTo("/recent");
    }

    @Test
    void save_persistsAllFieldsCorrectly() {
        Instant now = Instant.now();
        RequestMetricEntity saved = repository.save(
                new RequestMetricEntity("/orders/{id}", "GET", 200, 145L, now));

        RequestMetricEntity reloaded = repository.findById(saved.getId()).orElseThrow();

        assertThat(reloaded.getEndpoint()).isEqualTo("/orders/{id}");
        assertThat(reloaded.getHttpMethod()).isEqualTo("GET");
        assertThat(reloaded.getStatusCode()).isEqualTo(200);
        assertThat(reloaded.getDurationMillis()).isEqualTo(145L);
    }

    private RequestMetricEntity metric(String endpoint, Instant timestamp) {
        return new RequestMetricEntity(endpoint, "GET", 200, 100L, timestamp);
    }
}
