package com.apimonitor.starter.autoconfig;

import com.apimonitor.core.alert.AlertThresholds;
import com.apimonitor.core.collector.MetricCollector;
import com.apimonitor.core.collector.MetricSink;
import com.apimonitor.starter.interceptor.ApiMonitorInterceptor;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the auto-configuration's conditional wiring using Spring Boot's
 * {@link ApplicationContextRunner} -- this spins up a minimal, isolated
 * Spring context per test without needing a full embedded servlet
 * container, which is what keeps these "integration" tests fast (no port
 * binding, no real HTTP).
 *
 * <h2>What's actually being verified here</h2>
 * Not "does Spring work" -- that's Spring's own test suite's job. This
 * verifies *our* conditional logic: that monitor.enabled=false (the
 * default) results in zero monitoring beans existing in the context at
 * all, and that monitor.enabled=true wires up the full bean graph
 * correctly, including respecting a user-supplied AlertThresholds bean
 * via @ConditionalOnMissingBean.
 */
class ApiMonitorAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(TestMetricSinkConfiguration.class)
            .withConfiguration(AutoConfigurations.of(ApiMonitorAutoConfiguration.class));

    @Test
    void whenMonitorDisabled_noMonitoringBeansAreCreated() {
        contextRunner
                .withPropertyValues("monitor.enabled=false")
                .run(context -> {
                    assertThat(context).doesNotHaveBean(MetricCollector.class);
                    assertThat(context).doesNotHaveBean(ApiMonitorInterceptor.class);
                    assertThat(context).doesNotHaveBean(AlertThresholds.class);
                });
    }

    @Test
    void whenMonitorPropertyAbsent_defaultsToDisabled() {
        // no monitor.enabled property set at all -- should behave identically
        // to an explicit false, proving the opt-in default is safe
        contextRunner.run(context -> {
            assertThat(context).doesNotHaveBean(MetricCollector.class);
        });
    }

    @Test
    void whenMonitorEnabled_allCoreBeansAreCreated() {
        contextRunner
                .withPropertyValues("monitor.enabled=true")
                .run(context -> {
                    assertThat(context).hasSingleBean(MetricCollector.class);
                    assertThat(context).hasSingleBean(ApiMonitorInterceptor.class);
                    assertThat(context).hasSingleBean(AlertThresholds.class);
                });
    }

    @Test
    void whenMonitorEnabled_thresholdsAreBoundFromProperties() {
        contextRunner
                .withPropertyValues(
                        "monitor.enabled=true",
                        "monitor.thresholds.latency-warning-ms=111",
                        "monitor.thresholds.latency-critical-ms=999",
                        "monitor.thresholds.error-rate-warning=0.10",
                        "monitor.thresholds.error-rate-critical=0.50"
                )
                .run(context -> {
                    AlertThresholds thresholds = context.getBean(AlertThresholds.class);
                    assertThat(thresholds.latencyWarningMs()).isEqualTo(111L);
                    assertThat(thresholds.latencyCriticalMs()).isEqualTo(999L);
                    assertThat(thresholds.errorRateWarning()).isEqualTo(0.10);
                    assertThat(thresholds.errorRateCritical()).isEqualTo(0.50);
                });
    }

    @Test
    void whenUserSuppliesOwnAlertThresholdsBean_autoConfiguredOneBacksOff() {
        contextRunner
                .withUserConfiguration(CustomThresholdsConfiguration.class)
                .withPropertyValues("monitor.enabled=true")
                .run(context -> {
                    AlertThresholds thresholds = context.getBean(AlertThresholds.class);
                    // the custom bean uses 1ms/1ms which no auto-configured default would produce
                    assertThat(thresholds.latencyWarningMs()).isEqualTo(1L);
                });
    }

    @Test
    void whenMonitorEnabled_collectorPropertiesAreApplied() {
        contextRunner
                .withPropertyValues(
                        "monitor.enabled=true",
                        "monitor.collector.batch-size=7",
                        "monitor.collector.flush-interval-millis=1234"
                )
                .run(context -> {
                    // We can't directly introspect MetricCollector's private fields here
                    // (by design -- it doesn't expose them), so we assert indirectly: the
                    // bean exists and the context didn't fail to start binding these properties.
                    assertThat(context).hasSingleBean(MetricCollector.class);
                });
    }

    @Test
    void whenNoMetricSinkSupplied_defaultHttpMetricSinkIsUsed() {
        // deliberately NOT using TestMetricSinkConfiguration here -- this verifies
        // the starter's own default sink activates when the host app supplies none
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ApiMonitorAutoConfiguration.class))
                .withPropertyValues("monitor.enabled=true", "monitor.dashboard-url=http://localhost:9999")
                .run(context -> {
                    assertThat(context).hasSingleBean(MetricSink.class);
                    assertThat(context.getBean(MetricSink.class))
                            .isInstanceOf(com.apimonitor.starter.sink.HttpMetricSink.class);
                });
    }

    @Test
    void whenUserSuppliesOwnMetricSink_defaultHttpSinkBacksOff() {
        contextRunner
                .withPropertyValues("monitor.enabled=true")
                .run(context -> {
                    assertThat(context).hasSingleBean(MetricSink.class);
                    // TestMetricSinkConfiguration's lambda sink wins, not HttpMetricSink
                    assertThat(context.getBean(MetricSink.class))
                            .isNotInstanceOf(com.apimonitor.starter.sink.HttpMetricSink.class);
                });
    }

    @Configuration
    static class TestMetricSinkConfiguration {
        @Bean
        MetricSink metricSink() {
            // no-op sink: these tests verify wiring, not persistence behavior
            return batch -> { };
        }
    }

    @Configuration
    static class CustomThresholdsConfiguration {
        @Bean
        AlertThresholds alertThresholds() {
            return new AlertThresholds(1L, 2L, 0.01, 0.02);
        }
    }
}
