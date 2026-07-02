package com.apimonitor.starter.autoconfig;

import com.apimonitor.core.alert.AlertThresholds;
import com.apimonitor.core.collector.MetricCollector;
import com.apimonitor.core.collector.MetricSink;
import com.apimonitor.starter.config.ApiMonitorProperties;
import com.apimonitor.starter.interceptor.ApiMonitorInterceptor;
import com.apimonitor.starter.sink.HttpMetricSink;
import jakarta.annotation.PreDestroy;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * The entry point Spring Boot discovers via
 * {@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}
 * (the Spring Boot 3 mechanism that replaced the old {@code spring.factories}
 * file). This is what makes the framework usable with nothing more than
 * adding the Maven dependency and setting one property.
 *
 * <h2>Why {@code @ConditionalOnProperty} at the class level</h2>
 * Gating the entire configuration class on {@code monitor.enabled=true} --
 * rather than gating individual beans -- means that when monitoring is
 * disabled, none of these beans are even considered for creation. That's
 * deliberately stronger than "the interceptor exists but does nothing": a
 * disabled monitor should have zero footprint in the host application's
 * context, not a dormant one.
 *
 * <h2>Why {@code MetricSink} is injected, not constructed inline</h2>
 * This class builds the {@link MetricCollector}, but the {@link MetricSink}
 * it hands the collector comes from Spring's bean graph. By default (see
 * {@link #defaultMetricSink}), that's an {@code HttpMetricSink} that POSTs
 * batches to a separately-running dashboard service -- which is what makes
 * this starter usable standalone, in any Spring Boot application, with no
 * JPA or Postgres dependency required. A host application that wants to
 * persist directly (e.g. the dashboard application itself, monitoring its
 * own traffic) can supply its own {@code MetricSink} bean, which wins over
 * the default via {@code @ConditionalOnMissingBean}.
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "monitor", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(ApiMonitorProperties.class)
public class ApiMonitorAutoConfiguration {

    private MetricCollector metricCollector;

    @Bean
    @ConditionalOnMissingBean(MetricSink.class)
    public MetricSink defaultMetricSink(ApiMonitorProperties properties) {
        return new HttpMetricSink(new RestTemplate(), properties.getDashboardUrl());
    }

    @Bean
    @ConditionalOnMissingBean
    public MetricCollector metricCollector(ApiMonitorProperties properties, MetricSink metricSink) {
        ApiMonitorProperties.CollectorProperties collectorProps = properties.getCollector();
        this.metricCollector = new MetricCollector(
                metricSink,
                collectorProps.getQueueCapacity(),
                collectorProps.getBatchSize(),
                collectorProps.getFlushIntervalMillis()
        );
        this.metricCollector.start();
        return this.metricCollector;
    }

    @Bean
    @ConditionalOnMissingBean
    public AlertThresholds alertThresholds(ApiMonitorProperties properties) {
        ApiMonitorProperties.ThresholdProperties t = properties.getThresholds();
        return new AlertThresholds(
                t.getLatencyWarningMs(),
                t.getLatencyCriticalMs(),
                t.getErrorRateWarning(),
                t.getErrorRateCritical()
        );
    }

    @Bean
    public ApiMonitorInterceptor apiMonitorInterceptor(MetricCollector metricCollector) {
        return new ApiMonitorInterceptor(metricCollector);
    }

    /**
     * Registers the interceptor against the include/exclude patterns from
     * configuration. This nested {@code @Bean} (rather than the
     * auto-configuration class itself implementing {@code WebMvcConfigurer})
     * keeps the MVC-registration concern visually separate from the bean
     * wiring above -- a minor readability choice, but one worth being able
     * to explain if asked "why is this a separate bean."
     */
    @Bean
    public WebMvcConfigurer apiMonitorWebMvcConfigurer(ApiMonitorInterceptor interceptor, ApiMonitorProperties properties) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(interceptor)
                        .addPathPatterns(properties.getIncludePatterns())
                        .excludePathPatterns(properties.getExcludePatterns());
            }
        };
    }

    /**
     * Ensures the collector's background thread drains its queue and
     * stops cleanly when the Spring context shuts down, instead of being
     * killed mid-flush by JVM exit. Without this, the last few seconds of
     * traffic before a graceful shutdown could be silently lost.
     */
    @PreDestroy
    public void shutdown() {
        if (metricCollector != null) {
            metricCollector.stop();
        }
    }
}
