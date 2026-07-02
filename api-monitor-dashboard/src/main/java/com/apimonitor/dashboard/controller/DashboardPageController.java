package com.apimonitor.dashboard.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Serves the dashboard's HTML shell. Deliberately thin: this controller
 * does not fetch any data itself. The Thymeleaf template it returns loads
 * all dashboard data client-side via fetch() calls against
 * {@link AnalyticsController} and {@link AlertController} and renders it
 * with Chart.js -- that's what makes the dashboard "live" (data refreshes
 * on an interval without a full page reload) rather than a server-rendered
 * snapshot that goes stale the moment the page loads.
 */
@Controller
@RequestMapping("/monitor")
public class DashboardPageController {

    @GetMapping
    public String dashboard() {
        return "dashboard";
    }
}
