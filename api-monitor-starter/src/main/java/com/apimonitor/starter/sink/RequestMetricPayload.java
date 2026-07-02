package com.apimonitor.starter.sink;

import com.apimonitor.core.model.RequestMetric;

import java.time.Instant;

/**
 * Wire-format mirror of {@code RequestMetric} for JSON (de)serialization
 * over HTTP. Kept as a separate class from the core record rather than
 * serializing {@code RequestMetric} directly: core stays free of any
 * Jackson annotations or dependency, and this class is free to evolve its
 * wire shape (e.g. adding a schema version field later) without touching
 * core at all.
 */
public record RequestMetricPayload(
        String endpoint,
        String httpMethod,
        int statusCode,
        long durationMillis,
        Instant timestamp
) {
    public static RequestMetricPayload from(RequestMetric metric) {
        return new RequestMetricPayload(
                metric.endpoint(),
                metric.httpMethod(),
                metric.statusCode(),
                metric.durationMillis(),
                metric.timestamp()
        );
    }
}
