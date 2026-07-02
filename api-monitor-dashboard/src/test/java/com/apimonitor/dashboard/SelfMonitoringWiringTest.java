package com.apimonitor.dashboard;

import com.apimonitor.core.collector.MetricCollector;
import com.apimonitor.core.collector.MetricSink;
import com.apimonitor.dashboard.service.JpaMetricSink;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.DynamicPropertyRegistry;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the specific cross-module wiring claim made throughout this
 * project's documentation: that when this dashboard application runs with
 * monitoring enabled, its own {@link JpaMetricSink} bean -- not the
 * starter's default {@code HttpMetricSink} -- ends up wired into the
 * auto-configured {@link MetricCollector}. If this ever regressed (e.g.
 * someone accidentally removed the {@code @Component} on
 * {@code JpaMetricSink}), every other test in this module would still
 * pass, because monitoring is disabled in the default test profile -- this
 * is the one test specifically targeting that gap.
 */
@SpringBootTest
@ActiveProfiles("test")
class SelfMonitoringWiringTest {

    @DynamicPropertySource
    static void enableMonitoring(DynamicPropertyRegistry registry) {
        registry.add("monitor.enabled", () -> "true");
    }

    @Autowired
    private MetricSink metricSink;

    @Autowired
    private MetricCollector metricCollector;

    @Test
    void whenSelfMonitoringEnabled_jpaMetricSinkIsUsedNotHttpSink() {
        assertThat(metricSink).isInstanceOf(JpaMetricSink.class);
    }

    @Test
    void whenSelfMonitoringEnabled_metricCollectorBeanExists() {
        assertThat(metricCollector).isNotNull();
    }
}
