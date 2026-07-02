package com.apimonitor.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * The demo application. Run this alongside {@code api-monitor-dashboard}
 * to see the full integration: this app's traffic gets timed by an
 * interceptor it never registered itself, shipped over HTTP by a collector
 * it never started itself, and rendered on a dashboard it has no code-level
 * relationship to whatsoever -- everything is wired by
 * {@code api-monitor-starter}'s auto-configuration plus the single
 * {@code monitor.enabled=true} property in application.properties.
 */
@SpringBootApplication
public class DemoUserServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DemoUserServiceApplication.class, args);
    }
}
