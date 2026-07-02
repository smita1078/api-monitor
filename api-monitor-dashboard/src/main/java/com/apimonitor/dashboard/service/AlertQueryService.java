package com.apimonitor.dashboard.service;

import com.apimonitor.dashboard.dto.AlertDto;
import com.apimonitor.dashboard.entity.AlertEntity;
import com.apimonitor.dashboard.repository.AlertRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

/**
 * Read-only queries over persisted alerts, separated from
 * {@link AlertEvaluationService} (which writes) -- a small CQRS-flavored
 * split that keeps the "who creates alerts" and "who reads alerts for
 * display" responsibilities from tangling as the alerting logic grows
 * (e.g. if a future Slack-notification feature needs to read alerts too,
 * it depends on this service, not the scheduled evaluator).
 */
@Service
@RequiredArgsConstructor
public class AlertQueryService {

    private final AlertRepository alertRepository;

    public Page<AlertDto> getRecentAlerts(Pageable pageable) {
        return alertRepository.findAllByOrderByTriggeredAtDesc(pageable)
                .map(this::toDto);
    }

    private AlertDto toDto(AlertEntity entity) {
        return new AlertDto(
                entity.getId(),
                entity.getEndpoint(),
                entity.getHttpMethod(),
                entity.getType(),
                entity.getSeverity(),
                entity.getMessage(),
                entity.getTriggeredAt()
        );
    }
}
