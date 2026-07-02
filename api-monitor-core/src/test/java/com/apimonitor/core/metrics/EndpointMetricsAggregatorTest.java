package com.apimonitor.core.metrics;

import com.apimonitor.core.model.RequestMetric;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EndpointMetricsAggregatorTest {

    private final EndpointMetricsAggregator aggregator = new EndpointMetricsAggregator();

    @Test
    void aggregate_groupsByMethodAndEndpoint() {
        Instant now = Instant.now();
        List<RequestMetric> metrics = List.of(
                new RequestMetric("/users", "GET", 200, 100, now),
                new RequestMetric("/users", "GET", 200, 200, now),
                new RequestMetric("/users", "POST", 201, 150, now)
        );

        List<EndpointMetricsSnapshot> snapshots = aggregator.aggregate(metrics, 10);

        assertEquals(2, snapshots.size());
        EndpointMetricsSnapshot getUsers = findSnapshot(snapshots, "GET /users");
        assertEquals(2, getUsers.totalRequests());
        EndpointMetricsSnapshot postUsers = findSnapshot(snapshots, "POST /users");
        assertEquals(1, postUsers.totalRequests());
    }

    @Test
    void aggregate_computesCorrectAverageLatency() {
        Instant now = Instant.now();
        List<RequestMetric> metrics = List.of(
                new RequestMetric("/orders", "GET", 200, 100, now),
                new RequestMetric("/orders", "GET", 200, 300, now)
        );

        List<EndpointMetricsSnapshot> snapshots = aggregator.aggregate(metrics, 10);

        assertEquals(1, snapshots.size());
        assertEquals(200.0, snapshots.get(0).averageLatencyMs());
    }

    @Test
    void aggregate_computesCorrectErrorRate() {
        Instant now = Instant.now();
        List<RequestMetric> metrics = List.of(
                new RequestMetric("/checkout", "POST", 200, 100, now),
                new RequestMetric("/checkout", "POST", 500, 100, now),
                new RequestMetric("/checkout", "POST", 500, 100, now),
                new RequestMetric("/checkout", "POST", 200, 100, now)
        );

        List<EndpointMetricsSnapshot> snapshots = aggregator.aggregate(metrics, 10);

        assertEquals(0.5, snapshots.get(0).errorRate());
    }

    @Test
    void aggregate_computesThroughputFromWindowSeconds() {
        Instant now = Instant.now();
        List<RequestMetric> metrics = List.of(
                new RequestMetric("/health", "GET", 200, 5, now),
                new RequestMetric("/health", "GET", 200, 5, now),
                new RequestMetric("/health", "GET", 200, 5, now),
                new RequestMetric("/health", "GET", 200, 5, now)
        );

        List<EndpointMetricsSnapshot> snapshots = aggregator.aggregate(metrics, 2);

        assertEquals(2.0, snapshots.get(0).throughputPerSecond());
    }

    @Test
    void aggregate_emptyList_returnsEmptyList() {
        assertTrue(aggregator.aggregate(List.of(), 10).isEmpty());
    }

    @Test
    void aggregate_nullList_returnsEmptyList() {
        assertTrue(aggregator.aggregate(null, 10).isEmpty());
    }

    @Test
    void aggregate_zeroOrNegativeWindow_throws() {
        Instant now = Instant.now();
        List<RequestMetric> metrics = List.of(new RequestMetric("/x", "GET", 200, 1, now));
        assertThrows(IllegalArgumentException.class, () -> aggregator.aggregate(metrics, 0));
        assertThrows(IllegalArgumentException.class, () -> aggregator.aggregate(metrics, -5));
    }

    @Test
    void aggregate_withInferredWindow_usesTimestampSpan() {
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        Instant t10 = t0.plusSeconds(10);
        List<RequestMetric> metrics = List.of(
                new RequestMetric("/ping", "GET", 200, 1, t0),
                new RequestMetric("/ping", "GET", 200, 1, t10)
        );

        List<EndpointMetricsSnapshot> snapshots = aggregator.aggregate(metrics);

        // 2 requests over a 10-second inferred window => 0.2 req/sec
        assertEquals(0.2, snapshots.get(0).throughputPerSecond(), 0.0001);
    }

    private EndpointMetricsSnapshot findSnapshot(List<EndpointMetricsSnapshot> snapshots, String key) {
        return snapshots.stream()
                .filter(s -> s.key().equals(key))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No snapshot found for key: " + key));
    }
}
