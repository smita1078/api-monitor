package com.apimonitor.dashboard.repository;

import com.apimonitor.dashboard.entity.RequestMetricEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

/**
 * Repository for {@link RequestMetricEntity}.
 *
 * <h2>Native queries are Postgres-specific, deliberately</h2>
 * The time-bucketing queries below use {@code date_trunc(...)}, which is
 * Postgres syntax (H2 has a different, more limited bucketing story). This
 * trades portability for being able to push aggregation work down into the
 * database rather than dragging every raw row across the wire to bucket in
 * Java. Since this project's stated stack is Postgres end-to-end, that
 * tradeoff is a deliberate one, not an oversight -- worth calling out
 * explicitly because "why is this not JPQL" is a fair interview question.
 * The test suite for chart-bucketing queries therefore runs against a real
 * Postgres via Testcontainers rather than the H2 in-memory DB used for
 * faster repository tests elsewhere.
 */
public interface RequestMetricRepository extends JpaRepository<RequestMetricEntity, Long> {

    /**
     * Fetches all metrics within a time window, paginated. Used by the
     * aggregation service to build {@code EndpointMetricsSnapshot}s for a
     * given range rather than loading the entire table into memory.
     */
    Page<RequestMetricEntity> findByTimestampBetween(Instant from, Instant to, Pageable pageable);

    /**
     * Non-paginated variant used internally by the aggregation service,
     * which needs the *full* set of rows in the window to compute accurate
     * percentiles (you cannot correctly compute a P95 from one page of
     * results and ignore the rest).
     */
    List<RequestMetricEntity> findByTimestampBetween(Instant from, Instant to);

    /**
     * Powers the "Request Volume Over Time" chart: count of requests per
     * truncated time bucket. Bucketing is done in the database via
     * {@code date_trunc} rather than in Java, because pulling every raw row
     * back to the application just to bucket them in memory doesn't scale
     * and the database is much better at this than we are.
     */
    @Query(value = """
            SELECT date_trunc(:bucketUnit, timestamp) AS bucket, COUNT(*) AS requestCount
            FROM request_metrics
            WHERE timestamp BETWEEN :from AND :to
            GROUP BY bucket
            ORDER BY bucket ASC
            """, nativeQuery = true)
    List<Object[]> countByTimeBucket(@Param("from") Instant from, @Param("to") Instant to, @Param("bucketUnit") String bucketUnit);

    /**
     * Powers the "Latency Trend" chart: average duration per time bucket.
     */
    @Query(value = """
            SELECT date_trunc(:bucketUnit, timestamp) AS bucket, AVG(duration_millis) AS avgLatency
            FROM request_metrics
            WHERE timestamp BETWEEN :from AND :to
            GROUP BY bucket
            ORDER BY bucket ASC
            """, nativeQuery = true)
    List<Object[]> averageLatencyByTimeBucket(@Param("from") Instant from, @Param("to") Instant to, @Param("bucketUnit") String bucketUnit);

    /**
     * Powers the "Error Rate Trend" chart: fraction of requests with
     * status >= 400 per time bucket.
     */
    @Query(value = """
            SELECT date_trunc(:bucketUnit, timestamp) AS bucket,
                   CAST(SUM(CASE WHEN status_code >= 400 THEN 1 ELSE 0 END) AS double precision) / COUNT(*) AS errorRate
            FROM request_metrics
            WHERE timestamp BETWEEN :from AND :to
            GROUP BY bucket
            ORDER BY bucket ASC
            """, nativeQuery = true)
    List<Object[]> errorRateByTimeBucket(@Param("from") Instant from, @Param("to") Instant to, @Param("bucketUnit") String bucketUnit);

    long countByTimestampBetween(Instant from, Instant to);

    void deleteByTimestampBefore(Instant cutoff);
}
