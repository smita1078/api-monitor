package com.apimonitor.dashboard.controller;

import com.apimonitor.dashboard.dto.DashboardSummaryDto;
import com.apimonitor.dashboard.dto.EndpointSummaryDto;
import com.apimonitor.dashboard.dto.TimeSeriesPointDto;
import com.apimonitor.dashboard.service.AnalyticsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AnalyticsController.class)
class AnalyticsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AnalyticsService analyticsService;

    @Test
    void getSummary_returnsOkWithExpectedShape() throws Exception {
        when(analyticsService.getSummary(any(), any()))
                .thenReturn(new DashboardSummaryDto(100, 150.5, 400, 2.5));

        mockMvc.perform(get("/api/analytics/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRequests").value(100))
                .andExpect(jsonPath("$.averageLatencyMs").value(150.5))
                .andExpect(jsonPath("$.errorRatePercent").value(2.5));
    }

    @Test
    void getSummary_withInvalidTimeRange_returns400() throws Exception {
        Instant now = Instant.now();
        // 'from' after 'to' -- TimeRangeResolver should reject this before the service is even called
        mockMvc.perform(get("/api/analytics/summary")
                        .param("from", now.toString())
                        .param("to", now.minusSeconds(3600).toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Bad Request"));
    }

    @Test
    void getSlowestEndpoints_returnsOkWithList() throws Exception {
        when(analyticsService.getSlowestEndpoints(any(), any(), anyInt()))
                .thenReturn(List.of(new EndpointSummaryDto("/slow", "GET", 10, 1500.0, 1800, 1950, 0.0)));

        mockMvc.perform(get("/api/analytics/endpoints/slowest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].endpoint").value("/slow"))
                .andExpect(jsonPath("$[0].p95LatencyMs").value(1800));
    }

    @Test
    void getSlowestEndpoints_withLimitOverMax_returns400() throws Exception {
        mockMvc.perform(get("/api/analytics/endpoints/slowest").param("limit", "500"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getRequestVolumeTrend_withInvalidBucket_returns400() throws Exception {
        mockMvc.perform(get("/api/analytics/trends/request-volume").param("bucket", "fortnight"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getRequestVolumeTrend_withValidBucket_returnsOk() throws Exception {
        when(analyticsService.getRequestVolumeTrend(any(), any(), eqBucket()))
                .thenReturn(List.of(new TimeSeriesPointDto(Instant.now(), 42.0)));

        mockMvc.perform(get("/api/analytics/trends/request-volume").param("bucket", "hour"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].value").value(42.0));
    }

    private String eqBucket() {
        return org.mockito.ArgumentMatchers.eq("hour");
    }
}
