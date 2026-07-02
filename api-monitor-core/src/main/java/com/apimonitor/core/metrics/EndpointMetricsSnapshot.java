package com.apimonitor.core.metrics;

/**
 * A computed, point-in-time snapshot of metrics for one endpoint
 * (method + path combination). Produced by {@link EndpointMetricsAggregator}.
 *
 * @param endpoint        normalized request path
 * @param httpMethod      HTTP method
 * @param totalRequests   count of requests observed in the aggregation window
 * @param averageLatencyMs arithmetic mean latency
 * @param p50LatencyMs    50th percentile latency
 * @param p95LatencyMs    95th percentile latency
 * @param p99LatencyMs    99th percentile latency
 * @param errorRate       fraction (0.0-1.0) of requests with status >= 400
 * @param throughputPerSecond requests observed divided by window length in seconds
 */
public record EndpointMetricsSnapshot(
        String endpoint,
        String httpMethod,
        long totalRequests,
        double averageLatencyMs,
        long p50LatencyMs,
        long p95LatencyMs,
        long p99LatencyMs,
        double errorRate,
        double throughputPerSecond
) {

    public String key() {
        return httpMethod + " " + endpoint;
    }
}
