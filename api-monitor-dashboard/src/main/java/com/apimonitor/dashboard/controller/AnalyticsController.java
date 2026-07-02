package com.apimonitor.dashboard.controller;

import com.apimonitor.dashboard.dto.DashboardSummaryDto;
import com.apimonitor.dashboard.dto.EndpointSummaryDto;
import com.apimonitor.dashboard.dto.TimeSeriesPointDto;
import com.apimonitor.dashboard.service.AnalyticsService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * The JSON API the dashboard's Chart.js frontend calls. Kept entirely
 * separate from {@link DashboardPageController} (which serves Thymeleaf
 * HTML) -- mixing "returns a view name" and "returns JSON" in one
 * controller class is a common source of confusion about what a given
 * method actually returns; splitting them removes that ambiguity entirely.
 */
@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
@Validated
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @GetMapping("/summary")
    public DashboardSummaryDto getSummary(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        var range = TimeRangeResolver.resolve(from, to);
        return analyticsService.getSummary(range.from(), range.to());
    }

    @GetMapping("/endpoints/slowest")
    public List<EndpointSummaryDto> getSlowestEndpoints(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int limit) {
        var range = TimeRangeResolver.resolve(from, to);
        return analyticsService.getSlowestEndpoints(range.from(), range.to(), limit);
    }

    @GetMapping("/endpoints/highest-errors")
    public List<EndpointSummaryDto> getHighestErrorEndpoints(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int limit) {
        var range = TimeRangeResolver.resolve(from, to);
        return analyticsService.getHighestErrorEndpoints(range.from(), range.to(), limit);
    }

    @GetMapping("/trends/request-volume")
    public List<TimeSeriesPointDto> getRequestVolumeTrend(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(defaultValue = "minute") String bucket) {
        var range = TimeRangeResolver.resolve(from, to);
        return analyticsService.getRequestVolumeTrend(range.from(), range.to(), validateBucket(bucket));
    }

    @GetMapping("/trends/latency")
    public List<TimeSeriesPointDto> getLatencyTrend(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(defaultValue = "minute") String bucket) {
        var range = TimeRangeResolver.resolve(from, to);
        return analyticsService.getLatencyTrend(range.from(), range.to(), validateBucket(bucket));
    }

    @GetMapping("/trends/error-rate")
    public List<TimeSeriesPointDto> getErrorRateTrend(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(defaultValue = "minute") String bucket) {
        var range = TimeRangeResolver.resolve(from, to);
        return analyticsService.getErrorRateTrend(range.from(), range.to(), validateBucket(bucket));
    }

    /**
     * Restricts the bucket unit to a fixed allowlist before it reaches a
     * native SQL query. {@code date_trunc}'s unit argument is a plain
     * string parameter in the query, not something Postgres lets you
     * meaningfully prepared-statement-bind type-check -- so validating
     * against a fixed set here is what keeps an arbitrary query parameter
     * from being interpolated into SQL in any form.
     */
    private String validateBucket(String bucket) {
        if (!List.of("minute", "hour", "day").contains(bucket)) {
            throw new IllegalArgumentException("bucket must be one of: minute, hour, day");
        }
        return bucket;
    }
}
