package com.apimonitor.dashboard.repository;

import com.apimonitor.core.alert.Alert;
import com.apimonitor.dashboard.entity.AlertEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class AlertRepositoryTest {

    @Autowired
    private AlertRepository repository;

    @Test
    void findAllByOrderByTriggeredAtDesc_returnsNewestFirst() {
        Instant now = Instant.now();
        repository.save(alert("/old", now.minus(1, ChronoUnit.HOURS)));
        repository.save(alert("/new", now));

        var page = repository.findAllByOrderByTriggeredAtDesc(PageRequest.of(0, 10));

        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getContent().get(0).getEndpoint()).isEqualTo("/new");
        assertThat(page.getContent().get(1).getEndpoint()).isEqualTo("/old");
    }

    @Test
    void existsByEndpointAndHttpMethodAndTypeAndTriggeredAtAfter_findsMatchWithinWindow() {
        Instant now = Instant.now();
        repository.save(alert("/users", now));

        boolean exists = repository.existsByEndpointAndHttpMethodAndTypeAndTriggeredAtAfter(
                "/users", "GET", Alert.AlertType.HIGH_LATENCY, now.minusSeconds(60));

        assertThat(exists).isTrue();
    }

    @Test
    void existsByEndpointAndHttpMethodAndTypeAndTriggeredAtAfter_returnsFalseOutsideWindow() {
        Instant now = Instant.now();
        repository.save(alert("/users", now.minus(1, ChronoUnit.HOURS)));

        boolean exists = repository.existsByEndpointAndHttpMethodAndTypeAndTriggeredAtAfter(
                "/users", "GET", Alert.AlertType.HIGH_LATENCY, now.minusSeconds(60));

        assertThat(exists).isFalse();
    }

    @Test
    void existsByEndpointAndHttpMethodAndTypeAndTriggeredAtAfter_distinguishesByType() {
        Instant now = Instant.now();
        repository.save(alert("/users", now)); // HIGH_LATENCY

        boolean existsForDifferentType = repository.existsByEndpointAndHttpMethodAndTypeAndTriggeredAtAfter(
                "/users", "GET", Alert.AlertType.HIGH_ERROR_RATE, now.minusSeconds(60));

        assertThat(existsForDifferentType).isFalse();
    }

    @Test
    void countByTriggeredAtBetween_countsWithinRange() {
        Instant now = Instant.now();
        repository.save(alert("/a", now));
        repository.save(alert("/b", now));
        repository.save(alert("/c", now.minus(1, ChronoUnit.DAYS)));

        long count = repository.countByTriggeredAtBetween(now.minusSeconds(60), now.plusSeconds(60));

        assertThat(count).isEqualTo(2);
    }

    private AlertEntity alert(String endpoint, Instant triggeredAt) {
        return new AlertEntity(endpoint, "GET", Alert.AlertType.HIGH_LATENCY, Alert.AlertSeverity.WARNING,
                "test alert", 750.0, 500.0, triggeredAt);
    }
}
