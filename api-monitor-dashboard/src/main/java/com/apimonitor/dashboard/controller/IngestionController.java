package com.apimonitor.dashboard.controller;

import com.apimonitor.dashboard.entity.RequestMetricEntity;
import com.apimonitor.dashboard.repository.RequestMetricRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

/**
 * Receives metric batches POSTed by remote applications using
 * {@code api-monitor-starter}'s default {@code HttpMetricSink}. This is
 * the network seam described on {@code HttpMetricSink}: a monitored
 * application's collector ships batches here instead of writing to a
 * database it has no access to.
 *
 * <p>This is intentionally the *only* place outside the demo app's own
 * traffic where {@link RequestMetricEntity} rows get created from
 * untrusted external input, so it's also the one place in this module
 * that does payload-shape validation (size limits, required fields) on
 * every field rather than trusting the caller.
 */
@RestController
@RequestMapping("/api/ingest")
@RequiredArgsConstructor
@Slf4j
public class IngestionController {

    private static final int MAX_BATCH_SIZE = 1000;

    private final RequestMetricRepository repository;

    @PostMapping("/metrics")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Transactional
    public void ingest(@Valid @RequestBody List<MetricPayload> batch) {
        // @Valid on a List<T> controller-method parameter cascades into each
        // element automatically as of Spring Framework 5.2+ -- no per-element
        // @Valid needed on the type argument itself. A MethodArgumentNotValidException
        // here is caught by GlobalExceptionHandler and mapped to a 400.
        if (batch.size() > MAX_BATCH_SIZE) {
            throw new IllegalArgumentException("Batch size " + batch.size() + " exceeds maximum of " + MAX_BATCH_SIZE);
        }

        List<RequestMetricEntity> entities = batch.stream()
                .map(p -> new RequestMetricEntity(p.endpoint(), p.httpMethod(), p.statusCode(), p.durationMillis(), p.timestamp()))
                .toList();

        repository.saveAll(entities);
        log.debug("Ingested {} metrics via HTTP", entities.size());
    }

    /**
     * Mirrors {@code api-monitor-starter}'s {@code RequestMetricPayload}
     * wire shape, but lives independently here rather than as a shared
     * dependency -- the producer (starter) and consumer (this controller)
     * of this JSON contract should be free to evolve on separate
     * schedules, the same way two independent microservices integrating
     * over a REST contract would be in practice. Field-level validation
     * lives here because this is the trust boundary: anything arriving
     * over HTTP from a remote, possibly-different-version starter must be
     * checked, not assumed well-formed.
     */
    public record MetricPayload(
            @NotBlank String endpoint,
            @NotBlank String httpMethod,
            @Min(100) @Max(599) int statusCode,
            @Min(0) long durationMillis,
            @NotNull Instant timestamp
    ) {
    }
}
