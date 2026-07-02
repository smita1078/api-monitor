package com.apimonitor.dashboard.dto;

/**
 * One row in either the "Top 10 Slowest Endpoints" or "Highest Error
 * Endpoints" table. Both tables show the same shape of data sorted
 * differently, so one DTO serves both rather than two near-identical ones.
 */
public record EndpointSummaryDto(
        String endpoint,
        String httpMethod,
        long totalRequests,
        double averageLatencyMs,
        long p95LatencyMs,
        long p99LatencyMs,
        double errorRatePercent
) {
}
