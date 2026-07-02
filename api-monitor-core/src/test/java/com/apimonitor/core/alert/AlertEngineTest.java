package com.apimonitor.core.alert;

import com.apimonitor.core.metrics.EndpointMetricsSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AlertEngineTest {

    private AlertEngine engine;

    @BeforeEach
    void setUp() {
        // warning at 500ms/5% error, critical at 2000ms/20% error
        engine = new AlertEngine(new AlertThresholds(500L, 2000L, 0.05, 0.20));
    }

    @Test
    void evaluate_healthySnapshot_producesNoAlerts() {
        EndpointMetricsSnapshot snapshot = snapshot(100, 0.0);
        assertTrue(engine.evaluate(snapshot).isEmpty());
    }

    @Test
    void evaluate_latencyAboveWarningBelowCritical_producesWarningAlert() {
        EndpointMetricsSnapshot snapshot = snapshot(750, 0.0);

        List<Alert> alerts = engine.evaluate(snapshot);

        assertEquals(1, alerts.size());
        assertEquals(Alert.AlertType.HIGH_LATENCY, alerts.get(0).type());
        assertEquals(Alert.AlertSeverity.WARNING, alerts.get(0).severity());
    }

    @Test
    void evaluate_latencyAboveCritical_producesCriticalAlertNotWarning() {
        EndpointMetricsSnapshot snapshot = snapshot(3000, 0.0);

        List<Alert> alerts = engine.evaluate(snapshot);

        assertEquals(1, alerts.size());
        assertEquals(Alert.AlertSeverity.CRITICAL, alerts.get(0).severity());
    }

    @Test
    void evaluate_errorRateAboveCritical_producesCriticalAlert() {
        EndpointMetricsSnapshot snapshot = snapshot(100, 0.30);

        List<Alert> alerts = engine.evaluate(snapshot);

        assertEquals(1, alerts.size());
        assertEquals(Alert.AlertType.HIGH_ERROR_RATE, alerts.get(0).type());
        assertEquals(Alert.AlertSeverity.CRITICAL, alerts.get(0).severity());
    }

    @Test
    void evaluate_bothThresholdsBreached_producesTwoAlerts() {
        EndpointMetricsSnapshot snapshot = snapshot(3000, 0.30);

        List<Alert> alerts = engine.evaluate(snapshot);

        assertEquals(2, alerts.size());
    }

    @Test
    void evaluate_exactlyAtWarningThreshold_triggersWarning() {
        // boundary check: >= comparison, not >
        EndpointMetricsSnapshot snapshot = snapshot(500, 0.0);

        List<Alert> alerts = engine.evaluate(snapshot);

        assertEquals(1, alerts.size());
        assertEquals(Alert.AlertSeverity.WARNING, alerts.get(0).severity());
    }

    @Test
    void evaluateAll_mixOfHealthyAndUnhealthySnapshots_returnsOnlyBreaches() {
        List<EndpointMetricsSnapshot> snapshots = List.of(
                snapshot(100, 0.0),   // healthy
                snapshot(3000, 0.0)   // critical latency
        );

        List<Alert> alerts = engine.evaluateAll(snapshots);

        assertEquals(1, alerts.size());
    }

    @Test
    void thresholds_criticalBelowWarning_throwsOnConstruction() {
        assertThrows(IllegalArgumentException.class, () -> new AlertThresholds(1000L, 500L, 0.05, 0.20));
    }

    @Test
    void thresholds_invalidErrorRateRange_throwsOnConstruction() {
        assertThrows(IllegalArgumentException.class, () -> new AlertThresholds(500L, 2000L, -0.1, 0.20));
        assertThrows(IllegalArgumentException.class, () -> new AlertThresholds(500L, 2000L, 0.05, 1.5));
    }

    @Test
    void thresholds_defaults_areInternallyConsistent() {
        AlertThresholds defaults = AlertThresholds.defaults();
        assertTrue(defaults.latencyCriticalMs() > defaults.latencyWarningMs());
        assertTrue(defaults.errorRateCritical() > defaults.errorRateWarning());
    }

    private EndpointMetricsSnapshot snapshot(long p95, double errorRate) {
        return new EndpointMetricsSnapshot("/test", "GET", 100, p95, p95, p95, p95, errorRate, 10.0);
    }
}
