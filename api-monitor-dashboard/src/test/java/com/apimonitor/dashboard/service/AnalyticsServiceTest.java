package com.apimonitor.dashboard.service;

import com.apimonitor.dashboard.dto.DashboardSummaryDto;
import com.apimonitor.dashboard.dto.EndpointSummaryDto;
import com.apimonitor.dashboard.entity.RequestMetricEntity;
import com.apimonitor.dashboard.repository.RequestMetricRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock
    private RequestMetricRepository repository;

    private AnalyticsService service;

    @Test
    void getSummary_withNoMetrics_returnsZeroedSummary() {
        service = new AnalyticsService(repository);
        Instant now = Instant.now();
        when(repository.findByTimestampBetween(any(), any())).thenReturn(List.of());

        DashboardSummaryDto summary = service.getSummary(now.minusSeconds(60), now);

        assertEquals(0, summary.totalRequests());
        assertEquals(0.0, summary.averageLatencyMs());
        assertEquals(0, summary.p95LatencyMs());
        assertEquals(0.0, summary.errorRatePercent());
    }

    @Test
    void getSummary_computesCorrectAggregatesAcrossMultipleEndpoints() {
        service = new AnalyticsService(repository);
        Instant now = Instant.now();
        List<RequestMetricEntity> entities = List.of(
                new RequestMetricEntity("/a", "GET", 200, 100, now),
                new RequestMetricEntity("/b", "GET", 500, 300, now),
                new RequestMetricEntity("/a", "GET", 200, 200, now)
        );
        when(repository.findByTimestampBetween(any(), any())).thenReturn(entities);

        DashboardSummaryDto summary = service.getSummary(now.minusSeconds(60), now);

        assertEquals(3, summary.totalRequests());
        assertEquals(200.0, summary.averageLatencyMs());
        // 1 error out of 3 = 33.33...%
        assertEquals(33.33, summary.errorRatePercent(), 0.01);
    }

    @Test
    void getSlowestEndpoints_sortsDescendingByP95() {
        service = new AnalyticsService(repository);
        Instant now = Instant.now();
        List<RequestMetricEntity> entities = List.of(
                new RequestMetricEntity("/fast", "GET", 200, 50, now),
                new RequestMetricEntity("/slow", "GET", 200, 2000, now),
                new RequestMetricEntity("/medium", "GET", 200, 500, now)
        );
        when(repository.findByTimestampBetween(any(), any())).thenReturn(entities);

        List<EndpointSummaryDto> result = service.getSlowestEndpoints(now.minusSeconds(60), now, 10);

        assertEquals(3, result.size());
        assertEquals("/slow", result.get(0).endpoint());
        assertEquals("/medium", result.get(1).endpoint());
        assertEquals("/fast", result.get(2).endpoint());
    }

    @Test
    void getSlowestEndpoints_respectsLimit() {
        service = new AnalyticsService(repository);
        Instant now = Instant.now();
        List<RequestMetricEntity> entities = List.of(
                new RequestMetricEntity("/a", "GET", 200, 100, now),
                new RequestMetricEntity("/b", "GET", 200, 200, now),
                new RequestMetricEntity("/c", "GET", 200, 300, now)
        );
        when(repository.findByTimestampBetween(any(), any())).thenReturn(entities);

        List<EndpointSummaryDto> result = service.getSlowestEndpoints(now.minusSeconds(60), now, 2);

        assertEquals(2, result.size());
    }

    @Test
    void getHighestErrorEndpoints_excludesZeroErrorEndpoints() {
        service = new AnalyticsService(repository);
        Instant now = Instant.now();
        List<RequestMetricEntity> entities = List.of(
                new RequestMetricEntity("/healthy", "GET", 200, 100, now),
                new RequestMetricEntity("/healthy", "GET", 200, 100, now),
                new RequestMetricEntity("/flaky", "GET", 500, 100, now),
                new RequestMetricEntity("/flaky", "GET", 200, 100, now)
        );
        when(repository.findByTimestampBetween(any(), any())).thenReturn(entities);

        List<EndpointSummaryDto> result = service.getHighestErrorEndpoints(now.minusSeconds(60), now, 10);

        assertEquals(1, result.size());
        assertEquals("/flaky", result.get(0).endpoint());
    }

    @Test
    void getHighestErrorEndpoints_sortsDescendingByErrorRate() {
        service = new AnalyticsService(repository);
        Instant now = Instant.now();
        List<RequestMetricEntity> entities = List.of(
                new RequestMetricEntity("/mostly-fine", "GET", 200, 100, now),
                new RequestMetricEntity("/mostly-fine", "GET", 200, 100, now),
                new RequestMetricEntity("/mostly-fine", "GET", 500, 100, now),
                new RequestMetricEntity("/always-fails", "GET", 500, 100, now)
        );
        when(repository.findByTimestampBetween(any(), any())).thenReturn(entities);

        List<EndpointSummaryDto> result = service.getHighestErrorEndpoints(now.minusSeconds(60), now, 10);

        assertEquals("/always-fails", result.get(0).endpoint());
        assertEquals("/mostly-fine", result.get(1).endpoint());
    }

    private static <T> T any() {
        return org.mockito.ArgumentMatchers.any();
    }
}
