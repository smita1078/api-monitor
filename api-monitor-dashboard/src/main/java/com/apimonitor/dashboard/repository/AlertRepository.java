package com.apimonitor.dashboard.repository;

import com.apimonitor.dashboard.entity.AlertEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;

public interface AlertRepository extends JpaRepository<AlertEntity, Long> {

    /**
     * Powers the "Recent Alerts" table on the dashboard, newest first,
     * paginated so the table doesn't have to load the entire alert history.
     */
    Page<AlertEntity> findAllByOrderByTriggeredAtDesc(Pageable pageable);

    /**
     * Used by the deduplication check in {@code AlertPersistenceService}:
     * "has this exact endpoint+type already alerted recently?" -- prevents
     * an ongoing issue from generating a new row every single flush cycle.
     */
    boolean existsByEndpointAndHttpMethodAndTypeAndTriggeredAtAfter(
            String endpoint, String httpMethod, com.apimonitor.core.alert.Alert.AlertType type, Instant after);

    long countByTriggeredAtBetween(Instant from, Instant to);
}
