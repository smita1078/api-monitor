package com.apimonitor.dashboard.dto;

/**
 * Powers the four summary cards on the dashboard: Total Requests, Average
 * Latency, P95 Latency, Error Rate. A flat DTO (not the richer
 * {@code EndpointMetricsSnapshot}) because the dashboard's top-level cards
 * are intentionally global-aggregate, not per-endpoint -- they answer "how
 * is the whole API doing right now," which is a different question than
 * any single endpoint's snapshot answers.
 */
public record DashboardSummaryDto(
        long totalRequests,
        double averageLatencyMs,
        long p95LatencyMs,
        double errorRatePercent
) {
}
