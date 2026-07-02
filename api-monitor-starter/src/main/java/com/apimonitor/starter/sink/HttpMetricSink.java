package com.apimonitor.starter.sink;

import com.apimonitor.core.collector.MetricSink;
import com.apimonitor.core.model.RequestMetric;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.List;

/**
 * The default {@link MetricSink} when a host application has no better
 * sink of its own: POSTs each flushed batch as JSON to the dashboard
 * service's ingestion endpoint.
 *
 * <h2>Why this is the right default, not just a fallback</h2>
 * This is what makes {@code api-monitor-starter} genuinely standalone --
 * any Spring Boot application can add the starter dependency and point it
 * at a dashboard instance over the network, with zero JPA or Postgres
 * dependency in the monitored application itself. That mirrors how real
 * APM agents work: the agent in your application process batches and ships
 * data to a separate collector service, it doesn't write to the
 * observability backend's database directly.
 *
 * <h2>Why failures are swallowed here, not retried</h2>
 * {@link MetricSink#flush} is documented to never throw for ordinary
 * failures, and that contract matters even more over HTTP than it did for
 * the in-process case: a transient network blip talking to the dashboard
 * must never become a a reason the *monitored* application's collector
 * thread dies. Retry/backoff is a reasonable enhancement (noted as a
 * limitation below) but deliberately out of scope for a first version --
 * adding it means deciding queuing, max-retry, and dead-letter semantics,
 * which is real design work, not a one-line addition.
 *
 * <h2>Known limitation</h2>
 * A failed POST drops that batch permanently; there is no on-disk or
 * in-memory retry buffer beyond the collector's own queue. For a
 * production version, a small local ring-buffer-backed retry queue (or
 * just accepting at-most-once delivery, which most metrics pipelines do
 * anyway) would be the next increment -- worth saying out loud in an
 * interview as "here's what v2 looks like," not glossing over.
 */
@Slf4j
public class HttpMetricSink implements MetricSink {

    private final RestTemplate restTemplate;
    private final String ingestUrl;

    public HttpMetricSink(RestTemplate restTemplate, String dashboardBaseUrl) {
        this.restTemplate = restTemplate;
        this.ingestUrl = dashboardBaseUrl.replaceAll("/+$", "") + "/api/ingest/metrics";
    }

    @Override
    public void flush(List<RequestMetric> batch) {
        if (batch.isEmpty()) {
            return;
        }
        try {
            List<RequestMetricPayload> payload = batch.stream().map(RequestMetricPayload::from).toList();
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            restTemplate.postForEntity(ingestUrl, new HttpEntity<>(payload, headers), Void.class);
        } catch (RestClientException e) {
            // Per the MetricSink contract: never let a transport failure propagate
            // out of flush() and kill the collector thread.
            log.warn("Failed to ship {} metrics to dashboard at {}: {}", batch.size(), ingestUrl, e.getMessage());
        }
    }
}
