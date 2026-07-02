package com.apimonitor.starter.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;

import java.util.List;

/**
 * Binds every {@code monitor.*} property from the host application's
 * {@code application.properties}/{@code .yml} to this object. Spring Boot's
 * configuration-processor annotation (see the starter's pom.xml) generates
 * IDE metadata so these properties get autocomplete + descriptions in
 * IntelliJ/VS Code -- a small touch, but it's exactly the kind of polish
 * that makes a starter feel like a real library instead of a demo.
 *
 * <h2>Why properties instead of a Java config class</h2>
 * The whole point of this framework is "zero code changes" integration.
 * Properties files are the one thing every Spring Boot app already has,
 * so binding configuration there (rather than requiring a {@code @Bean}
 * override or a Java config class) is what makes "just add the dependency
 * and set monitor.enabled=true" literally true.
 */
@ConfigurationProperties(prefix = "monitor")
public class ApiMonitorProperties {

    /**
     * Master switch. When false, no auto-configuration in this starter
     * activates -- the interceptor is never registered and the collector
     * is never started. Defaults to false: monitoring should be an
     * explicit opt-in, not a surprise the first time someone adds this
     * dependency transitively.
     */
    private boolean enabled = false;

    /**
     * Path patterns to monitor, in Spring's AntPathMatcher syntax.
     * Defaults to everything.
     */
    private List<String> includePatterns = List.of("/**");

    /**
     * Path patterns to exclude from monitoring even if they match an
     * include pattern -- e.g. the monitoring dashboard's own endpoints,
     * health checks, and static assets, none of which are interesting
     * "business" API traffic and would otherwise pollute the dashboard
     * with noise about itself.
     */
    private List<String> excludePatterns = List.of(
            "/monitor/**", "/actuator/**", "/health", "/favicon.ico",
            "/css/**", "/js/**", "/static/**"
    );

    /**
     * Base URL of the dashboard service's ingestion endpoint, used by the
     * default {@code HttpMetricSink} when no other {@code MetricSink} bean
     * is supplied. Irrelevant if the host application supplies its own
     * sink bean (e.g. the dashboard application itself, which persists
     * directly via JPA and never needs this property).
     */
    private String dashboardUrl = "http://localhost:8080";

    @NestedConfigurationProperty
    private CollectorProperties collector = new CollectorProperties();

    @NestedConfigurationProperty
    private ThresholdProperties thresholds = new ThresholdProperties();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public List<String> getIncludePatterns() {
        return includePatterns;
    }

    public void setIncludePatterns(List<String> includePatterns) {
        this.includePatterns = includePatterns;
    }

    public List<String> getExcludePatterns() {
        return excludePatterns;
    }

    public void setExcludePatterns(List<String> excludePatterns) {
        this.excludePatterns = excludePatterns;
    }

    public String getDashboardUrl() {
        return dashboardUrl;
    }

    public void setDashboardUrl(String dashboardUrl) {
        this.dashboardUrl = dashboardUrl;
    }

    public CollectorProperties getCollector() {
        return collector;
    }

    public void setCollector(CollectorProperties collector) {
        this.collector = collector;
    }

    public ThresholdProperties getThresholds() {
        return thresholds;
    }

    public void setThresholds(ThresholdProperties thresholds) {
        this.thresholds = thresholds;
    }

    /**
     * Tuning knobs for the async {@code MetricCollector}. Exposed as
     * properties (rather than hardcoded) because the right batch size and
     * flush interval genuinely depend on the host application's traffic
     * volume -- a low-traffic internal tool and a high-throughput public
     * API should not share defaults.
     */
    public static class CollectorProperties {
        /** Max in-flight metrics before new ones are dropped under backpressure. */
        private int queueCapacity = 10_000;
        /** Flush once this many metrics have accumulated. */
        private int batchSize = 100;
        /** Flush at least this often (ms) even if batchSize hasn't been reached. */
        private long flushIntervalMillis = 5_000;

        public int getQueueCapacity() {
            return queueCapacity;
        }

        public void setQueueCapacity(int queueCapacity) {
            this.queueCapacity = queueCapacity;
        }

        public int getBatchSize() {
            return batchSize;
        }

        public void setBatchSize(int batchSize) {
            this.batchSize = batchSize;
        }

        public long getFlushIntervalMillis() {
            return flushIntervalMillis;
        }

        public void setFlushIntervalMillis(long flushIntervalMillis) {
            this.flushIntervalMillis = flushIntervalMillis;
        }
    }

    /**
     * Alert threshold overrides. Any field left null/zero falls back to
     * {@code AlertThresholds.defaults()} -- see {@code ApiMonitorAutoConfiguration}.
     */
    public static class ThresholdProperties {
        private long latencyWarningMs = 500L;
        private long latencyCriticalMs = 2000L;
        private double errorRateWarning = 0.05;
        private double errorRateCritical = 0.20;

        public long getLatencyWarningMs() {
            return latencyWarningMs;
        }

        public void setLatencyWarningMs(long latencyWarningMs) {
            this.latencyWarningMs = latencyWarningMs;
        }

        public long getLatencyCriticalMs() {
            return latencyCriticalMs;
        }

        public void setLatencyCriticalMs(long latencyCriticalMs) {
            this.latencyCriticalMs = latencyCriticalMs;
        }

        public double getErrorRateWarning() {
            return errorRateWarning;
        }

        public void setErrorRateWarning(double errorRateWarning) {
            this.errorRateWarning = errorRateWarning;
        }

        public double getErrorRateCritical() {
            return errorRateCritical;
        }

        public void setErrorRateCritical(double errorRateCritical) {
            this.errorRateCritical = errorRateCritical;
        }
    }
}
