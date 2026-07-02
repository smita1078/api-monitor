package com.apimonitor.core.alert;

import java.time.Instant;

/**
 * A single alert produced by {@link AlertEngine} when an endpoint's metrics
 * breach a configured threshold.
 *
 * <p>This is a core-module record (no JPA annotations here on purpose --
 * persistence is a dashboard-module concern; core stays storage-agnostic so
 * the alerting logic can be tested with zero database involved).
 */
public record Alert(
        String endpoint,
        String httpMethod,
        AlertType type,
        AlertSeverity severity,
        String message,
        double observedValue,
        double thresholdValue,
        Instant triggeredAt
) {

    public enum AlertType {
        HIGH_LATENCY,
        HIGH_ERROR_RATE
    }

    public enum AlertSeverity {
        WARNING,
        CRITICAL
    }
}
