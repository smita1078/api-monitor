package com.apimonitor.dashboard.entity;

import com.apimonitor.core.alert.Alert;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * JPA entity persisting one {@code com.apimonitor.core.alert.Alert}.
 * Stores {@link Alert.AlertType} and {@link Alert.AlertSeverity} as
 * {@code STRING} enums rather than {@code ORDINAL} -- ordinal storage
 * silently corrupts historical data the moment someone reorders or inserts
 * a new enum constant; string storage costs a few extra bytes per row and
 * is immune to that entire class of bug.
 */
@Entity
@Table(name = "alerts", indexes = {
        @Index(name = "idx_alerts_triggered_at", columnList = "triggered_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AlertEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "endpoint", nullable = false, length = 512)
    private String endpoint;

    @Column(name = "http_method", nullable = false, length = 16)
    private String httpMethod;

    @Enumerated(EnumType.STRING)
    @Column(name = "alert_type", nullable = false, length = 32)
    private Alert.AlertType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 16)
    private Alert.AlertSeverity severity;

    @Column(name = "message", nullable = false, length = 1024)
    private String message;

    @Column(name = "observed_value", nullable = false)
    private double observedValue;

    @Column(name = "threshold_value", nullable = false)
    private double thresholdValue;

    @Column(name = "triggered_at", nullable = false)
    private Instant triggeredAt;

    public AlertEntity(String endpoint, String httpMethod, Alert.AlertType type, Alert.AlertSeverity severity,
                        String message, double observedValue, double thresholdValue, Instant triggeredAt) {
        this.endpoint = endpoint;
        this.httpMethod = httpMethod;
        this.type = type;
        this.severity = severity;
        this.message = message;
        this.observedValue = observedValue;
        this.thresholdValue = thresholdValue;
        this.triggeredAt = triggeredAt;
    }
}
