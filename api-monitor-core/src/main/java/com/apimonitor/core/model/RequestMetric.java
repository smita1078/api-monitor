package com.apimonitor.core.model;

import java.time.Instant;

/**
 * A single captured fact about one HTTP request, produced by the interceptor
 * layer (in api-monitor-starter) and consumed by the metrics engine and
 * persistence layer (in api-monitor-dashboard).
 *
 * <p>Deliberately a {@code record}: this object is created once, handed off
 * to a queue, and never mutated. Immutability here isn't a style preference --
 * it removes an entire class of concurrency bugs at the producer/consumer
 * boundary between the interceptor thread and the background flush thread.
 *
 * @param endpoint      the request path, normalized (path variables collapsed,
 *                      e.g. {@code /users/42} becomes {@code /users/{id}})
 * @param httpMethod    GET, POST, PUT, DELETE, etc.
 * @param statusCode    HTTP response status
 * @param durationMillis wall-clock time from interceptor preHandle to afterCompletion
 * @param timestamp     when the request was received
 */
public record RequestMetric(
        String endpoint,
        String httpMethod,
        int statusCode,
        long durationMillis,
        Instant timestamp
) {

    /**
     * @return true if statusCode is in the 4xx or 5xx range.
     */
    public boolean isError() {
        return statusCode >= 400;
    }

    /**
     * @return true if statusCode is in the 5xx range specifically -- used to
     * weight server errors more heavily than client errors in alerting.
     */
    public boolean isServerError() {
        return statusCode >= 500;
    }
}
