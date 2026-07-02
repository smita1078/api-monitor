package com.apimonitor.core.alert;

import com.apimonitor.core.metrics.EndpointMetricsSnapshot;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Evaluates {@link EndpointMetricsSnapshot} instances against
 * {@link AlertThresholds} and produces {@link Alert}s for any breach.
 *
 * <h2>Design: stateless evaluation, not a long-lived stateful monitor</h2>
 * This engine does not track "alert already fired, don't repeat" state
 * itself -- it is a pure function: snapshot + thresholds in, list of alerts
 * out. Deduplication / "don't re-alert every 10 seconds for the same
 * ongoing issue" is a presentation/notification concern, handled by the
 * dashboard module when it persists alerts (e.g. by checking for an
 * existing unresolved alert before inserting a new row). Keeping this class
 * pure makes it trivial to unit test: build a snapshot, assert on the
 * alerts list, no mocking required.
 */
public final class AlertEngine {

    private final AlertThresholds thresholds;

    public AlertEngine(AlertThresholds thresholds) {
        this.thresholds = thresholds;
    }

    /**
     * Evaluates a single endpoint snapshot, returning zero, one, or two
     * alerts (an endpoint can simultaneously breach both latency and error
     * rate thresholds).
     */
    public List<Alert> evaluate(EndpointMetricsSnapshot snapshot) {
        List<Alert> alerts = new ArrayList<>();

        evaluateLatency(snapshot).ifPresent(alerts::add);
        evaluateErrorRate(snapshot).ifPresent(alerts::add);

        return alerts;
    }

    /**
     * Evaluates a batch of snapshots (e.g. all endpoints in the current
     * aggregation window) and returns the combined alert list.
     */
    public List<Alert> evaluateAll(List<EndpointMetricsSnapshot> snapshots) {
        List<Alert> alerts = new ArrayList<>();
        for (EndpointMetricsSnapshot snapshot : snapshots) {
            alerts.addAll(evaluate(snapshot));
        }
        return alerts;
    }

    private java.util.Optional<Alert> evaluateLatency(EndpointMetricsSnapshot snapshot) {
        long p95 = snapshot.p95LatencyMs();

        if (p95 >= thresholds.latencyCriticalMs()) {
            return java.util.Optional.of(buildAlert(
                    snapshot, Alert.AlertType.HIGH_LATENCY, Alert.AlertSeverity.CRITICAL,
                    p95, thresholds.latencyCriticalMs(),
                    "P95 latency %dms exceeds critical threshold %dms".formatted(p95, thresholds.latencyCriticalMs())
            ));
        }
        if (p95 >= thresholds.latencyWarningMs()) {
            return java.util.Optional.of(buildAlert(
                    snapshot, Alert.AlertType.HIGH_LATENCY, Alert.AlertSeverity.WARNING,
                    p95, thresholds.latencyWarningMs(),
                    "P95 latency %dms exceeds warning threshold %dms".formatted(p95, thresholds.latencyWarningMs())
            ));
        }
        return java.util.Optional.empty();
    }

    private java.util.Optional<Alert> evaluateErrorRate(EndpointMetricsSnapshot snapshot) {
        double errorRate = snapshot.errorRate();

        if (errorRate >= thresholds.errorRateCritical()) {
            return java.util.Optional.of(buildAlert(
                    snapshot, Alert.AlertType.HIGH_ERROR_RATE, Alert.AlertSeverity.CRITICAL,
                    errorRate, thresholds.errorRateCritical(),
                    "Error rate %.1f%% exceeds critical threshold %.1f%%".formatted(errorRate * 100, thresholds.errorRateCritical() * 100)
            ));
        }
        if (errorRate >= thresholds.errorRateWarning()) {
            return java.util.Optional.of(buildAlert(
                    snapshot, Alert.AlertType.HIGH_ERROR_RATE, Alert.AlertSeverity.WARNING,
                    errorRate, thresholds.errorRateWarning(),
                    "Error rate %.1f%% exceeds warning threshold %.1f%%".formatted(errorRate * 100, thresholds.errorRateWarning() * 100)
            ));
        }
        return java.util.Optional.empty();
    }

    private Alert buildAlert(EndpointMetricsSnapshot snapshot, Alert.AlertType type, Alert.AlertSeverity severity,
                              double observedValue, double thresholdValue, String message) {
        return new Alert(
                snapshot.endpoint(),
                snapshot.httpMethod(),
                type,
                severity,
                message,
                observedValue,
                thresholdValue,
                Instant.now()
        );
    }
}
