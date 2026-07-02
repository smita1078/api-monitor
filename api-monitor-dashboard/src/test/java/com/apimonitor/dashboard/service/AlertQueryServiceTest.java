package com.apimonitor.dashboard.service;

import com.apimonitor.core.alert.Alert;
import com.apimonitor.dashboard.dto.AlertDto;
import com.apimonitor.dashboard.entity.AlertEntity;
import com.apimonitor.dashboard.repository.AlertRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AlertQueryServiceTest {

    @Mock
    private AlertRepository alertRepository;

    @Test
    void getRecentAlerts_mapsEntitiesToDtos() {
        AlertQueryService service = new AlertQueryService(alertRepository);
        Instant now = Instant.now();
        AlertEntity entity = new AlertEntity("/users", "GET", Alert.AlertType.HIGH_LATENCY,
                Alert.AlertSeverity.WARNING, "P95 latency exceeded", 750.0, 500.0, now);
        Pageable pageable = PageRequest.of(0, 10);
        Page<AlertEntity> page = new PageImpl<>(List.of(entity), pageable, 1);

        when(alertRepository.findAllByOrderByTriggeredAtDesc(pageable)).thenReturn(page);

        Page<AlertDto> result = service.getRecentAlerts(pageable);

        assertEquals(1, result.getTotalElements());
        AlertDto dto = result.getContent().get(0);
        assertEquals("/users", dto.endpoint());
        assertEquals(Alert.AlertSeverity.WARNING, dto.severity());
        assertEquals("P95 latency exceeded", dto.message());
    }
}
