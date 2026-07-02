package com.apimonitor.dashboard.dto;

import com.apimonitor.core.alert.Alert;

import java.time.Instant;

/**
 * One row in the "Recent Alerts" table.
 */
public record AlertDto(
        Long id,
        String endpoint,
        String httpMethod,
        Alert.AlertType type,
        Alert.AlertSeverity severity,
        String message,
        Instant triggeredAt
) {
}
