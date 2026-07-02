package com.apimonitor.core.alert;

/**
 * Threshold configuration consumed by {@link AlertEngine}.
 *
 * <p>Two thresholds per metric (warning/critical) rather than one, because a
 * single threshold forces a binary "fine / not fine" view of latency and
 * error rate that doesn't match how on-call engineers actually triage --
 * a P95 of 1.2s past a 1s threshold is "worth a look", not the same severity
 * as 8s past it. Modeling that distinction here means the dashboard and any
 * future notification channel (Slack, PagerDuty) can route warnings and
 * criticals differently without re-deriving severity downstream.
 */
public record AlertThresholds(
        long latencyWarningMs,
        long latencyCriticalMs,
        double errorRateWarning,
        double errorRateCritical
) {

    /**
     * Reasonable out-of-the-box defaults for a typical internal REST API.
     * Exposed as a static factory (not a no-arg constructor) so it reads as
     * an explicit choice at the call site rather than implicit magic.
     */
    public static AlertThresholds defaults() {
        return new AlertThresholds(500L, 2000L, 0.05, 0.20);
    }

    public AlertThresholds {
        if (latencyWarningMs <= 0 || latencyCriticalMs <= 0) {
            throw new IllegalArgumentException("latency thresholds must be positive");
        }
        if (latencyCriticalMs < latencyWarningMs) {
            throw new IllegalArgumentException("critical latency threshold must be >= warning threshold");
        }
        if (errorRateWarning < 0 || errorRateWarning > 1 || errorRateCritical < 0 || errorRateCritical > 1) {
            throw new IllegalArgumentException("error rate thresholds must be between 0.0 and 1.0");
        }
        if (errorRateCritical < errorRateWarning) {
            throw new IllegalArgumentException("critical error rate threshold must be >= warning threshold");
        }
    }
}
