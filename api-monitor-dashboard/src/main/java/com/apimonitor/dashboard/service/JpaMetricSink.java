package com.apimonitor.dashboard.service;

import com.apimonitor.core.collector.MetricSink;
import com.apimonitor.core.model.RequestMetric;
import com.apimonitor.dashboard.entity.RequestMetricEntity;
import com.apimonitor.dashboard.repository.RequestMetricRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * The concrete {@link MetricSink} this application supplies to the
 * starter's auto-configured {@code MetricCollector}. Bridges the
 * framework-agnostic async collector (core module) to Postgres persistence
 * (this module) -- this class is the entire reason {@code MetricSink} is an
 * interface in core rather than a concrete JPA class living there.
 *
 * <h2>Why {@code saveAll} in one transaction, not one transaction per row</h2>
 * The collector already batches; persisting that batch as a single
 * {@code saveAll} inside one transaction means one round trip and one
 * commit per batch rather than N of each. Given batches default to 100
 * metrics, that's a meaningful reduction in database chatter for a
 * negligible increase in code complexity.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JpaMetricSink implements MetricSink {

    private final RequestMetricRepository repository;

    @Override
    @Transactional
    public void flush(List<RequestMetric> batch) {
        if (batch.isEmpty()) {
            return;
        }
        List<RequestMetricEntity> entities = batch.stream()
                .map(RequestMetricEntityMapper::toEntity)
                .toList();
        repository.saveAll(entities);
        log.debug("Flushed batch of {} metrics to database", entities.size());
    }
}
