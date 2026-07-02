# Integration Guide

How to add API Monitor to an application that isn't part of this repo.

## Minimal integration

```xml
<dependency>
    <groupId>com.apimonitor</groupId>
    <artifactId>api-monitor-starter</artifactId>
    <version>1.0.0</version>
</dependency>
```

```properties
monitor.enabled=true
monitor.dashboard-url=http://your-dashboard-host:8080
```

This is genuinely the entire integration. No code changes, no bean
definitions required. The starter auto-registers a `HandlerInterceptor`
against every endpoint matching `monitor.include-patterns` (default:
everything) and ships batched metrics to your dashboard instance over HTTP.

## Customizing thresholds

```properties
monitor.thresholds.latency-warning-ms=300
monitor.thresholds.latency-critical-ms=1500
monitor.thresholds.error-rate-warning=0.02
monitor.thresholds.error-rate-critical=0.10
```

## Excluding paths

By default, the dashboard's own endpoints, actuator, and static assets are
excluded. Add your own:

```properties
monitor.exclude-patterns=/monitor/**,/actuator/**,/internal/**,/health
```

## Tuning the collector for your traffic volume

```properties
# Higher-traffic services: bigger batches, less frequent flushing
monitor.collector.batch-size=500
monitor.collector.flush-interval-millis=10000

# Lower-traffic / demo purposes: smaller batches so the dashboard
# reflects new traffic within a couple of seconds
monitor.collector.batch-size=20
monitor.collector.flush-interval-millis=2000
```

`monitor.collector.queue-capacity` controls how many in-flight metrics can
buffer before new ones are dropped under sustained overflow. Size this
relative to your expected requests-per-second multiplied by the time it
takes one flush cycle to complete.

## Supplying your own MetricSink

If your application can persist directly (e.g. it already has a connection
to the same Postgres instance the dashboard uses), define your own
`MetricSink` bean and it will be used instead of the default
`HttpMetricSink`, via Spring's `@ConditionalOnMissingBean`:

```java
@Configuration
public class MyMonitorConfig {

    @Bean
    public MetricSink metricSink(MyRepository repository) {
        return batch -> {
            // your own persistence logic
            repository.saveAll(batch);
        };
    }
}
```

Your bean must implement `com.apimonitor.core.collector.MetricSink`. Per
its contract, `flush()` should never throw for ordinary failures — log and
swallow, since losing a batch of monitoring data should never be allowed to
crash the collector's background thread.

## Verifying the integration worked

1. Start your application with `monitor.enabled=true`.
2. Make a few requests to any of your endpoints.
3. Within `monitor.collector.flush-interval-millis` (default 5 seconds),
   check your dashboard's `/api/analytics/summary` endpoint — `totalRequests`
   should reflect your traffic.
4. If nothing shows up, check your application logs for `WARN`-level
   messages from `HttpMetricSink` — these indicate the dashboard URL is
   unreachable, which is swallowed rather than thrown (per the `MetricSink`
   contract) but always logged.
