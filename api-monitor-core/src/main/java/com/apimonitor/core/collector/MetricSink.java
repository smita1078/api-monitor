package com.apimonitor.core.collector;

import com.apimonitor.core.model.RequestMetric;

import java.util.List;

/**
 * Abstraction over "what happens to a batch of metrics once we decide to
 * flush them." {@link MetricCollector} depends on this interface, not on
 * any concrete transport or persistence technology.
 *
 * <p>Two implementations exist in this project: {@code api-monitor-starter}
 * provides an HTTP-based default ({@code HttpMetricSink}) that POSTs
 * batches to the dashboard service -- this is what lets the starter be
 * used standalone, in any application, including ones that never see a
 * Postgres connection. {@code api-monitor-dashboard} separately provides a
 * JPA-backed sink ({@code JpaMetricSink}) that the dashboard application
 * itself uses to persist its own batches directly, skipping the network
 * hop, via {@code @ConditionalOnMissingBean} precedence.
 *
 * <p>This is also the seam that makes {@link MetricCollector} unit-testable
 * without a database or network: tests supply a sink that just appends to
 * an in-memory list and assert on it.
 */
public interface MetricSink {

    /**
     * Persists (or otherwise disposes of) a batch of metrics. Implementations
     * should not throw for ordinary persistence failures -- log and swallow,
     * since losing a batch of monitoring data should never take down the
     * host application. Let exceptions propagate only for programmer errors.
     */
    void flush(List<RequestMetric> batch);
}
