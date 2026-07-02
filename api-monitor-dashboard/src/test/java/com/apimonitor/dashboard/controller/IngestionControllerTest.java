package com.apimonitor.dashboard.controller;

import com.apimonitor.dashboard.repository.RequestMetricRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(IngestionController.class)
class IngestionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private RequestMetricRepository repository;

    @Test
    void ingest_withValidBatch_returns202AndPersists() throws Exception {
        var payload = List.of(Map.of(
                "endpoint", "/users",
                "httpMethod", "GET",
                "statusCode", 200,
                "durationMillis", 42,
                "timestamp", Instant.now().toString()
        ));

        mockMvc.perform(post("/api/ingest/metrics")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isAccepted());

        verify(repository).saveAll(any());
    }

    @Test
    void ingest_withBlankEndpoint_returns400AndDoesNotPersist() throws Exception {
        var payload = List.of(Map.of(
                "endpoint", "",
                "httpMethod", "GET",
                "statusCode", 200,
                "durationMillis", 42,
                "timestamp", Instant.now().toString()
        ));

        mockMvc.perform(post("/api/ingest/metrics")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isBadRequest());

        verify(repository, never()).saveAll(any());
    }

    @Test
    void ingest_withStatusCodeOutOfRange_returns400() throws Exception {
        var payload = List.of(Map.of(
                "endpoint", "/users",
                "httpMethod", "GET",
                "statusCode", 999,
                "durationMillis", 42,
                "timestamp", Instant.now().toString()
        ));

        mockMvc.perform(post("/api/ingest/metrics")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void ingest_withNegativeDuration_returns400() throws Exception {
        var payload = List.of(Map.of(
                "endpoint", "/users",
                "httpMethod", "GET",
                "statusCode", 200,
                "durationMillis", -5,
                "timestamp", Instant.now().toString()
        ));

        mockMvc.perform(post("/api/ingest/metrics")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void ingest_withEmptyBatch_returns202AndSkipsSave() throws Exception {
        mockMvc.perform(post("/api/ingest/metrics")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[]"))
                .andExpect(status().isAccepted());

        verify(repository, never()).saveAll(any());
    }
}
