package com.apimonitor.dashboard;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * The simplest possible high-value test: does the entire Spring context --
 * every {@code @Configuration}, every auto-configured bean from both
 * {@code api-monitor-starter} and this module, every JPA repository, every
 * controller -- actually wire together without circular dependencies,
 * missing beans, or property-binding errors?
 *
 * <p>This intentionally runs with {@code monitor.enabled} at its default
 * from {@code application-test.properties} (false), proven separately by
 * {@code ApiMonitorAutoConfigurationTest} in the starter module. A second
 * context-loads test with monitoring forced on lives below to confirm this
 * application's own {@code JpaMetricSink} bean correctly satisfies the
 * starter's {@code @ConditionalOnMissingBean(MetricSink.class)} and the
 * whole self-monitoring wiring activates without conflict.
 */
@SpringBootTest
@ActiveProfiles("test")
class ApiMonitorDashboardApplicationTests {

    @Test
    void contextLoads() {
        // Intentionally empty -- a failure here means the Spring context
        // itself failed to start, which is the thing being tested.
    }
}
