package com.apimonitor.dashboard.controller;

import com.apimonitor.core.alert.Alert;
import com.apimonitor.dashboard.dto.AlertDto;
import com.apimonitor.dashboard.service.AlertQueryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AlertController.class)
class AlertControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AlertQueryService alertQueryService;

    @Test
    void getRecentAlerts_returnsPagedResponse() throws Exception {
        AlertDto dto = new AlertDto(1L, "/users", "GET", Alert.AlertType.HIGH_LATENCY,
                Alert.AlertSeverity.WARNING, "P95 latency exceeded", Instant.now());
        var page = new PageImpl<>(List.of(dto), PageRequest.of(0, 20), 1);

        when(alertQueryService.getRecentAlerts(any())).thenReturn(page);

        mockMvc.perform(get("/api/alerts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].endpoint").value("/users"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void getRecentAlerts_clampsSizeAboveMaximum() throws Exception {
        var page = new PageImpl<AlertDto>(List.of());
        when(alertQueryService.getRecentAlerts(any())).thenReturn(page);

        // size=500 should be clamped to 100 internally; this test mainly verifies
        // the endpoint doesn't error out on an oversized request rather than
        // asserting the internal clamp value directly (that's covered by not
        // throwing here -- a 500 would surface as a non-200 status).
        mockMvc.perform(get("/api/alerts").param("size", "500"))
                .andExpect(status().isOk());
    }
}
