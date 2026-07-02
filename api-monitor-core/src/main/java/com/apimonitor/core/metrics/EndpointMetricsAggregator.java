package com.apimonitor.core.metrics;

import com.apimonitor.core.model.RequestMetric;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Groups a batch of {@link RequestMetric} facts by (method, endpoint) and
 * computes a {@link EndpointMetricsSnapshot} for each group.
 *
 * <p>This class is intentionally simple: it operates on whatever list of
 * metrics it's given (e.g. "everything in the last hour", fetched from the
 * database by the dashboard service). It does not own a clock, a window, or
 * any state -- the caller decides the time range, which keeps this class
 * trivially unit-testable with hand-built fixture data.
 */
public final class EndpointMetricsAggregator {

    /**
     * Groups the given metrics by "METHOD path" and computes one snapshot
     * per group.
     *
     * @param metrics       the raw facts to aggregate (e.g. one hour of data)
     * @param windowSeconds the length, in seconds, of the time window the
     *                      metrics were drawn from -- used only to compute
     *                      throughput (requests/sec). Must be > 0.
     * @return one snapshot per distinct (method, endpoint) pair, in no
     * particular order
     */
    public List<EndpointMetricsSnapshot> aggregate(List<RequestMetric> metrics, long windowSeconds) {
        if (windowSeconds <= 0) {
            throw new IllegalArgumentException("windowSeconds must be positive, got: " + windowSeconds);
        }
        if (metrics == null || metrics.isEmpty()) {
            return List.of();
        }

        Map<String, List<RequestMetric>> grouped = metrics.stream()
                .collect(Collectors.groupingBy(m -> m.httpMethod() + " " + m.endpoint()));

        return grouped.values().stream()
                .map(group -> toSnapshot(group, windowSeconds))
                .collect(Collectors.toList());
    }

    /**
     * Convenience overload defaulting the window to the span between the
     * earliest and latest timestamp in the given metrics (minimum 1 second,
     * to avoid division by zero on a single-instant batch).
     */
    public List<EndpointMetricsSnapshot> aggregate(List<RequestMetric> metrics) {
        if (metrics == null || metrics.isEmpty()) {
            return List.of();
        }
        long windowSeconds = inferWindowSeconds(metrics);
        return aggregate(metrics, windowSeconds);
    }

    private long inferWindowSeconds(List<RequestMetric> metrics) {
        var earliest = metrics.stream().map(RequestMetric::timestamp).min(Comparator.naturalOrder()).orElseThrow();
        var latest = metrics.stream().map(RequestMetric::timestamp).max(Comparator.naturalOrder()).orElseThrow();
        long seconds = Duration.between(earliest, latest).getSeconds();
        return Math.max(1, seconds);
    }

    private EndpointMetricsSnapshot toSnapshot(List<RequestMetric> group, long windowSeconds) {
        String endpoint = group.get(0).endpoint();
        String method = group.get(0).httpMethod();

        List<Long> durations = group.stream().map(RequestMetric::durationMillis).collect(Collectors.toList());
        List<Boolean> errorFlags = group.stream().map(RequestMetric::isError).collect(Collectors.toList());

        return new EndpointMetricsSnapshot(
                endpoint,
                method,
                group.size(),
                PercentileCalculator.average(durations),
                PercentileCalculator.p50(durations),
                PercentileCalculator.p95(durations),
                PercentileCalculator.p99(durations),
                PercentileCalculator.errorRate(errorFlags),
                (double) group.size() / windowSeconds
        );
    }
}
