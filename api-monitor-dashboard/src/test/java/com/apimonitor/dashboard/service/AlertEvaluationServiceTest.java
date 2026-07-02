package com.apimonitor.dashboard.service;

import com.apimonitor.core.alert.Alert;
import com.apimonitor.core.alert.AlertThresholds;
import com.apimonitor.dashboard.entity.AlertEntity;
import com.apimonitor.dashboard.entity.RequestMetricEntity;
import com.apimonitor.dashboard.repository.AlertRepository;
import com.apimonitor.dashboard.repository.RequestMetricRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AlertEvaluationServiceTest {

    @Mock
    private RequestMetricRepository metricRepository;
    @Mock
    private AlertRepository alertRepository;

    private final AlertThresholds thresholds = new AlertThresholds(500L, 2000L, 0.05, 0.20);

    @Test
    void evaluateAndPersistAlerts_withNoRecentMetrics_persistsNothing() {
        AlertEvaluationService service = new AlertEvaluationService(metricRepository, alertRepository, thresholds);
        when(metricRepository.findByTimestampBetween(any(), any())).thenReturn(List.of());

        service.evaluateAndPersistAlerts();

        verify(alertRepository, never()).save(any());
    }

    @Test
    void evaluateAndPersistAlerts_withHealthyMetrics_persistsNothing() {
        AlertEvaluationService service = new AlertEvaluationService(metricRepository, alertRepository, thresholds);
        Instant now = Instant.now();
        when(metricRepository.findByTimestampBetween(any(), any()))
                .thenReturn(List.of(new RequestMetricEntity("/healthy", "GET", 200, 50, now)));

        service.evaluateAndPersistAlerts();

        verify(alertRepository, never()).save(any());
    }

    @Test
    void evaluateAndPersistAlerts_withLatencyBreach_persistsOneAlert() {
        AlertEvaluationService service = new AlertEvaluationService(metricRepository, alertRepository, thresholds);
        Instant now = Instant.now();
        when(metricRepository.findByTimestampBetween(any(), any()))
                .thenReturn(List.of(new RequestMetricEntity("/slow", "GET", 200, 3000, now)));
        when(alertRepository.existsByEndpointAndHttpMethodAndTypeAndTriggeredAtAfter(any(), any(), any(), any()))
                .thenReturn(false);

        service.evaluateAndPersistAlerts();

        ArgumentCaptor<AlertEntity> captor = ArgumentCaptor.forClass(AlertEntity.class);
        verify(alertRepository).save(captor.capture());
        assertEquals(Alert.AlertType.HIGH_LATENCY, captor.getValue().getType());
        assertEquals("/slow", captor.getValue().getEndpoint());
    }

    @Test
    void evaluateAndPersistAlerts_whenDuplicateWithinCooldown_skipsPersistence() {
        AlertEvaluationService service = new AlertEvaluationService(metricRepository, alertRepository, thresholds);
        Instant now = Instant.now();
        when(metricRepository.findByTimestampBetween(any(), any()))
                .thenReturn(List.of(new RequestMetricEntity("/slow", "GET", 200, 3000, now)));
        when(alertRepository.existsByEndpointAndHttpMethodAndTypeAndTriggeredAtAfter(any(), any(), any(), any()))
                .thenReturn(true); // an identical alert already exists within the cooldown window

        service.evaluateAndPersistAlerts();

        verify(alertRepository, never()).save(any());
    }

    @Test
    void evaluateAndPersistAlerts_withBothBreaches_persistsTwoAlerts() {
        AlertEvaluationService service = new AlertEvaluationService(metricRepository, alertRepository, thresholds);
        Instant now = Instant.now();
        List<RequestMetricEntity> metrics = List.of(
                new RequestMetricEntity("/bad", "GET", 500, 3000, now),
                new RequestMetricEntity("/bad", "GET", 500, 3000, now)
        );
        when(metricRepository.findByTimestampBetween(any(), any())).thenReturn(metrics);
        when(alertRepository.existsByEndpointAndHttpMethodAndTypeAndTriggeredAtAfter(any(), any(), any(), any()))
                .thenReturn(false);

        service.evaluateAndPersistAlerts();

        verify(alertRepository, times(2)).save(any());
    }

    private static <T> T any() {
        return ArgumentMatchers.any();
    }
}
