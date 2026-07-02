package com.apimonitor.dashboard.service;

import com.apimonitor.core.alert.Alert;
import com.apimonitor.core.alert.AlertEngine;
import com.apimonitor.core.alert.AlertThresholds;
import com.apimonitor.core.metrics.EndpointMetricsAggregator;
import com.apimonitor.core.metrics.EndpointMetricsSnapshot;
import com.apimonitor.core.model.RequestMetric;
import com.apimonitor.dashboard.entity.AlertEntity;
import com.apimonitor.dashboard.repository.AlertRepository;
import com.apimonitor.dashboard.repository.RequestMetricRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Periodically re-evaluates recent metrics against {@link AlertThresholds}
 * (via core's {@link AlertEngine}) and persists any newly-triggered
 * alerts.
 *
 * <h2>Why scheduled re-evaluation, not "alert at ingestion time"</h2>
 * Evaluating one single request's latency against a threshold is
 * meaningless -- a single slow request is normal variance, not an
 * incident. What matters is the *aggregate* (P95 over a rolling window),
 * which by definition requires a population of requests, not one. So this
 * runs on a fixed schedule against a rolling window of recent metrics,
 * exactly mirroring how the dashboard's own charts are computed -- the
 * same {@link EndpointMetricsAggregator} that builds chart data here
 * builds the snapshots that feed the alert engine.
 *
 * <h2>Deduplication</h2>
 * Without deduplication, an endpoint stuck above threshold for ten minutes
 * with a one-minute evaluation interval would generate ten near-identical
 * alert rows. {@link AlertRepository#existsByEndpointAndHttpMethodAndTypeAndTriggeredAtAfter}
 * checks for an existing alert of the same (endpoint, method, type) within
 * a cooldown window before inserting a new one, so an ongoing issue
 * produces one alert per cooldown period, not one per evaluation tick.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AlertEvaluationService {

    private static final Duration EVALUATION_WINDOW = Duration.ofMinutes(5);
    private static final Duration DEDUPLICATION_COOLDOWN = Duration.ofMinutes(10);

    private final RequestMetricRepository metricRepository;
    private final AlertRepository alertRepository;
    private final AlertThresholds alertThresholds;

    private final EndpointMetricsAggregator aggregator = new EndpointMetricsAggregator();

    @Scheduled(fixedDelayString = "${monitor.alert-evaluation-interval-millis:60000}")
    @Transactional
    public void evaluateAndPersistAlerts() {
        Instant now = Instant.now();
        Instant windowStart = now.minus(EVALUATION_WINDOW);

        List<RequestMetric> recentMetrics = metricRepository.findByTimestampBetween(windowStart, now).stream()
                .map(RequestMetricEntityMapper::toDomain)
                .toList();

        if (recentMetrics.isEmpty()) {
            return;
        }

        List<EndpointMetricsSnapshot> snapshots = aggregator.aggregate(recentMetrics, EVALUATION_WINDOW.toSeconds());
        AlertEngine engine = new AlertEngine(alertThresholds);
        List<Alert> alerts = engine.evaluateAll(snapshots);

        int persisted = 0;
        for (Alert alert : alerts) {
            if (isDuplicateWithinCooldown(alert, now)) {
                continue;
            }
            alertRepository.save(RequestMetricEntityMapper.toEntity(alert));
            persisted++;
        }

        if (persisted > 0) {
            log.info("Persisted {} new alert(s) out of {} threshold breach(es) detected", persisted, alerts.size());
        }
    }

    private boolean isDuplicateWithinCooldown(Alert alert, Instant now) {
        Instant cooldownStart = now.minus(DEDUPLICATION_COOLDOWN);
        return alertRepository.existsByEndpointAndHttpMethodAndTypeAndTriggeredAtAfter(
                alert.endpoint(), alert.httpMethod(), alert.type(), cooldownStart
        );
    }
}
