package com.apimonitor.dashboard.service;

import com.apimonitor.core.alert.Alert;
import com.apimonitor.core.model.RequestMetric;
import com.apimonitor.dashboard.entity.AlertEntity;
import com.apimonitor.dashboard.entity.RequestMetricEntity;

/**
 * Converts between {@code api-monitor-core}'s framework-agnostic records
 * and this module's JPA entities. See the javadoc on
 * {@link RequestMetricEntity} for why these are two separate classes
 * rather than one annotated class shared across modules.
 */
public final class RequestMetricEntityMapper {

    private RequestMetricEntityMapper() {
    }

    public static RequestMetricEntity toEntity(RequestMetric metric) {
        return new RequestMetricEntity(
                metric.endpoint(),
                metric.httpMethod(),
                metric.statusCode(),
                metric.durationMillis(),
                metric.timestamp()
        );
    }

    public static RequestMetric toDomain(RequestMetricEntity entity) {
        return new RequestMetric(
                entity.getEndpoint(),
                entity.getHttpMethod(),
                entity.getStatusCode(),
                entity.getDurationMillis(),
                entity.getTimestamp()
        );
    }

    public static AlertEntity toEntity(Alert alert) {
        return new AlertEntity(
                alert.endpoint(),
                alert.httpMethod(),
                alert.type(),
                alert.severity(),
                alert.message(),
                alert.observedValue(),
                alert.thresholdValue(),
                alert.triggeredAt()
        );
    }
}
