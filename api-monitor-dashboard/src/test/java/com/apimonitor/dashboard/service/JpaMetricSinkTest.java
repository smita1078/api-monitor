package com.apimonitor.dashboard.service;

import com.apimonitor.core.model.RequestMetric;
import com.apimonitor.dashboard.entity.RequestMetricEntity;
import com.apimonitor.dashboard.repository.RequestMetricRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JpaMetricSinkTest {

    @Mock
    private RequestMetricRepository repository;

    @Test
    void flush_mapsAndSavesAllMetricsInBatch() {
        JpaMetricSink sink = new JpaMetricSink(repository);
        Instant now = Instant.now();
        List<RequestMetric> batch = List.of(
                new RequestMetric("/users", "GET", 200, 100, now),
                new RequestMetric("/orders", "POST", 201, 200, now)
        );

        sink.flush(batch);

        ArgumentCaptor<List<RequestMetricEntity>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        assertEquals(2, captor.getValue().size());
        assertEquals("/users", captor.getValue().get(0).getEndpoint());
        assertEquals("/orders", captor.getValue().get(1).getEndpoint());
    }

    @Test
    void flush_emptyBatch_doesNotCallRepository() {
        JpaMetricSink sink = new JpaMetricSink(repository);

        sink.flush(List.of());

        verify(repository, never()).saveAll(any());
    }
}
