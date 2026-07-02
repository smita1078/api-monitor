package com.apimonitor.dashboard.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * JPA entity persisting one {@code com.apimonitor.core.model.RequestMetric}.
 *
 * <h2>Why this is a separate class from {@code RequestMetric}, not the
 * same class with JPA annotations bolted on</h2>
 * {@code api-monitor-core} is deliberately framework-agnostic -- it has no
 * dependency on JPA, Hibernate, or even Spring. Putting {@code @Entity} on
 * the core record would mean core can no longer be used (or even compiled)
 * without pulling in JPA, which defeats the purpose of having a separate
 * core module at all. {@link RequestMetricEntityMapper} (in the service
 * package) converts between the two at the persistence boundary. The
 * slight duplication of fields is the price of that separation, and it's a
 * price worth paying: it keeps the dependency graph honest (core depends on
 * nothing; dashboard depends on core, not the other way around).
 */
@Entity
@Table(name = "request_metrics", indexes = {
        @Index(name = "idx_request_metrics_timestamp", columnList = "timestamp"),
        @Index(name = "idx_request_metrics_endpoint_method", columnList = "endpoint,http_method")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RequestMetricEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "endpoint", nullable = false, length = 512)
    private String endpoint;

    @Column(name = "http_method", nullable = false, length = 16)
    private String httpMethod;

    @Column(name = "status_code", nullable = false)
    private int statusCode;

    @Column(name = "duration_millis", nullable = false)
    private long durationMillis;

    @Column(name = "timestamp", nullable = false)
    private Instant timestamp;

    public RequestMetricEntity(String endpoint, String httpMethod, int statusCode, long durationMillis, Instant timestamp) {
        this.endpoint = endpoint;
        this.httpMethod = httpMethod;
        this.statusCode = statusCode;
        this.durationMillis = durationMillis;
        this.timestamp = timestamp;
    }
}
