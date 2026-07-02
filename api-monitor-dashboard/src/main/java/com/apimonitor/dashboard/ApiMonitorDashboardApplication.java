package com.apimonitor.dashboard;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Entry point for the dashboard application. This is the deployable unit:
 * it pulls in {@code api-monitor-core} and {@code api-monitor-starter} as
 * dependencies and, in this project's demo setup, monitors *itself*
 * (its own {@code /api/**} and {@code /monitor/**} aside) as well as
 * whatever other endpoints exist in the same JVM -- see
 * {@code demo-user-service} for the realistic scenario of monitoring a
 * separate application via the starter dependency alone.
 *
 * <p>{@code @EnableScheduling} activates {@code AlertEvaluationService}'s
 * {@code @Scheduled} method.
 */
@SpringBootApplication
@EnableScheduling
public class ApiMonitorDashboardApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiMonitorDashboardApplication.class, args);
    }
}
