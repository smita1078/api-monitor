package com.apimonitor.dashboard.service;

import com.apimonitor.core.metrics.EndpointMetricsAggregator;
import com.apimonitor.core.metrics.EndpointMetricsSnapshot;
import com.apimonitor.core.metrics.PercentileCalculator;
import com.apimonitor.core.model.RequestMetric;
import com.apimonitor.dashboard.dto.DashboardSummaryDto;
import com.apimonitor.dashboard.dto.EndpointSummaryDto;
import com.apimonitor.dashboard.dto.TimeSeriesPointDto;
import com.apimonitor.dashboard.repository.RequestMetricRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/**
 * Computes everything the dashboard displays except alerts (see
 * {@link AlertQueryService}). This is where {@code api-monitor-core}'s
 * pure aggregation/percentile logic actually gets used against real
 * persisted data -- this service fetches rows from Postgres and hands them
 * to {@link EndpointMetricsAggregator}, rather than duplicating that math
 * here. One percentile implementation, exercised by both unit tests (core
 * module, no DB) and this service (real data, DB-backed).
 */
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final RequestMetricRepository repository;
    private final EndpointMetricsAggregator aggregator = new EndpointMetricsAggregator();

    /**
     * Builds the four-card dashboard summary for the given window.
     */
    public DashboardSummaryDto getSummary(Instant from, Instant to) {
        List<RequestMetric> metrics = fetchDomainMetrics(from, to);

        if (metrics.isEmpty()) {
            return new DashboardSummaryDto(0, 0.0, 0, 0.0);
        }

        List<Long> durations = metrics.stream().map(RequestMetric::durationMillis).toList();
        List<Boolean> errorFlags = metrics.stream().map(RequestMetric::isError).toList();

        return new DashboardSummaryDto(
                metrics.size(),
                PercentileCalculator.average(durations),
                PercentileCalculator.p95(durations),
                PercentileCalculator.errorRate(errorFlags) * 100.0
        );
    }

    /**
     * The "Top 10 Slowest Endpoints" table: per-endpoint snapshots sorted
     * by P95 latency descending, limited to the requested count.
     */
    public List<EndpointSummaryDto> getSlowestEndpoints(Instant from, Instant to, int limit) {
        return aggregateSnapshots(from, to).stream()
                .sorted(Comparator.comparingLong(EndpointMetricsSnapshot::p95LatencyMs).reversed())
                .limit(limit)
                .map(this::toEndpointSummary)
                .toList();
    }

    /**
     * The "Highest Error Endpoints" table: per-endpoint snapshots sorted
     * by error rate descending, limited to the requested count. Endpoints
     * with zero errors are excluded -- a "highest error" table full of 0%
     * rows is noise, not signal.
     */
    public List<EndpointSummaryDto> getHighestErrorEndpoints(Instant from, Instant to, int limit) {
        return aggregateSnapshots(from, to).stream()
                .filter(s -> s.errorRate() > 0.0)
                .sorted(Comparator.comparingDouble(EndpointMetricsSnapshot::errorRate).reversed())
                .limit(limit)
                .map(this::toEndpointSummary)
                .toList();
    }

    /**
     * "Request Volume Over Time" chart data.
     *
     * @param bucketUnit a Postgres {@code date_trunc} unit: "minute", "hour", or "day"
     */
    public List<TimeSeriesPointDto> getRequestVolumeTrend(Instant from, Instant to, String bucketUnit) {
        return repository.countByTimeBucket(from, to, bucketUnit).stream()
                .map(row -> new TimeSeriesPointDto(toInstant(row[0]), ((Number) row[1]).doubleValue()))
                .toList();
    }

    /**
     * "Latency Trend" chart data: average latency per time bucket.
     */
    public List<TimeSeriesPointDto> getLatencyTrend(Instant from, Instant to, String bucketUnit) {
        return repository.averageLatencyByTimeBucket(from, to, bucketUnit).stream()
                .map(row -> new TimeSeriesPointDto(toInstant(row[0]), ((Number) row[1]).doubleValue()))
                .toList();
    }

    /**
     * "Error Rate Trend" chart data: error rate (as a percentage) per time bucket.
     */
    public List<TimeSeriesPointDto> getErrorRateTrend(Instant from, Instant to, String bucketUnit) {
        return repository.errorRateByTimeBucket(from, to, bucketUnit).stream()
                .map(row -> new TimeSeriesPointDto(toInstant(row[0]), ((Number) row[1]).doubleValue() * 100.0))
                .toList();
    }

    private List<EndpointMetricsSnapshot> aggregateSnapshots(Instant from, Instant to) {
        List<RequestMetric> metrics = fetchDomainMetrics(from, to);
        long windowSeconds = Math.max(1, to.getEpochSecond() - from.getEpochSecond());
        return aggregator.aggregate(metrics, windowSeconds);
    }

    private List<RequestMetric> fetchDomainMetrics(Instant from, Instant to) {
        return repository.findByTimestampBetween(from, to).stream()
                .map(RequestMetricEntityMapper::toDomain)
                .toList();
    }

    private EndpointSummaryDto toEndpointSummary(EndpointMetricsSnapshot snapshot) {
        return new EndpointSummaryDto(
                snapshot.endpoint(),
                snapshot.httpMethod(),
                snapshot.totalRequests(),
                snapshot.averageLatencyMs(),
                snapshot.p95LatencyMs(),
                snapshot.p99LatencyMs(),
                snapshot.errorRate() * 100.0
        );
    }

    /**
     * Native queries return JDBC driver-specific timestamp types
     * (e.g. {@code java.sql.Timestamp} or, with the Postgres driver under
     * some configurations, {@code java.time.OffsetDateTime}) in the
     * {@code Object[]} row rather than a guaranteed {@code Instant}. This
     * normalizes either shape into {@code Instant} at a single call site
     * rather than scattering casts across three near-identical stream
     * pipelines above.
     */
    private Instant toInstant(Object raw) {
        if (raw instanceof Instant instant) {
            return instant;
        }
        if (raw instanceof java.sql.Timestamp timestamp) {
            return timestamp.toInstant();
        }
        if (raw instanceof java.time.OffsetDateTime offsetDateTime) {
            return offsetDateTime.toInstant();
        }
        throw new IllegalStateException("Unexpected timestamp bucket type: " + raw.getClass());
    }
}
