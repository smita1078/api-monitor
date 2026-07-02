package com.apimonitor.core.collector;

import com.apimonitor.core.model.RequestMetric;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Captures {@link RequestMetric} facts off the request-handling thread and
 * batches them to a {@link MetricSink} on a single dedicated background
 * thread.
 *
 * <h2>Why this design (the question to expect in an interview)</h2>
 * The naive approach -- write to the database directly inside the
 * interceptor -- means every monitored HTTP request now pays the cost of a
 * DB round trip before it can return a response. A monitoring tool that
 * measurably slows down the application it monitors is a hard thing to
 * defend.
 * <p>
 * The other extreme -- a full message broker (Kafka/RabbitMQ) -- is the
 * right answer at real production scale, but pulling in a broker here would
 * bury the part of this project that's actually mine to defend (the
 * concurrency design, the percentile math, the alerting logic) under
 * infrastructure I'd just be name-dropping.
 * <p>
 * This sits deliberately in between: a bounded {@link BlockingQueue} that
 * the interceptor thread offers to (non-blocking, see {@link #record}), and
 * a single consumer thread that drains the queue and flushes batches to the
 * sink either every {@code flushIntervalMillis} or once {@code batchSize}
 * items have accumulated, whichever comes first.
 *
 * <h2>Backpressure policy</h2>
 * The queue is bounded. If producers (request threads) outpace the
 * consumer and the queue fills up, {@link #record} drops the new metric
 * and increments a dropped-count counter rather than blocking the caller.
 * Rationale: it is always better for a monitoring tool to lose some
 * observability data under extreme load than to add backpressure to the
 * monitored application's own request handling. The dropped count is
 * exposed via {@link #getDroppedCount()} so the dashboard can surface
 * "N metrics dropped due to queue overflow" -- an honest signal about the
 * tool's own health.
 */
public class MetricCollector {

    private static final Logger log = LoggerFactory.getLogger(MetricCollector.class);

    private final BlockingQueue<RequestMetric> queue;
    private final MetricSink sink;
    private final int batchSize;
    private final long flushIntervalMillis;

    private final AtomicLong droppedCount = new AtomicLong(0);
    private final AtomicLong acceptedCount = new AtomicLong(0);
    private final AtomicBoolean running = new AtomicBoolean(false);

    private Thread consumerThread;

    /**
     * @param sink                 destination for flushed batches
     * @param queueCapacity        max in-flight metrics before new ones are dropped
     * @param batchSize            flush once this many items have accumulated
     * @param flushIntervalMillis  flush at least this often even if batchSize hasn't been reached
     */
    public MetricCollector(MetricSink sink, int queueCapacity, int batchSize, long flushIntervalMillis) {
        if (queueCapacity <= 0 || batchSize <= 0 || flushIntervalMillis <= 0) {
            throw new IllegalArgumentException("queueCapacity, batchSize, and flushIntervalMillis must all be positive");
        }
        this.sink = sink;
        this.queue = new LinkedBlockingQueue<>(queueCapacity);
        this.batchSize = batchSize;
        this.flushIntervalMillis = flushIntervalMillis;
    }

    /**
     * Starts the background consumer thread. Idempotent: calling start()
     * on an already-running collector is a no-op.
     */
    public synchronized void start() {
        if (running.compareAndSet(false, true)) {
            consumerThread = new Thread(this::consumeLoop, "api-monitor-collector");
            consumerThread.setDaemon(true);
            consumerThread.start();
            log.info("MetricCollector started (batchSize={}, flushIntervalMillis={})", batchSize, flushIntervalMillis);
        }
    }

    /**
     * Signals the consumer thread to stop, waits briefly for it to drain
     * and flush whatever remains in the queue, then returns. Called from a
     * Spring {@code @PreDestroy} hook so an application shutdown doesn't
     * silently lose the last partial batch.
     */
    public void stop() {
        if (running.compareAndSet(true, false)) {
            if (consumerThread != null) {
                consumerThread.interrupt();
                try {
                    consumerThread.join(TimeUnit.SECONDS.toMillis(5));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            log.info("MetricCollector stopped. accepted={}, dropped={}", acceptedCount.get(), droppedCount.get());
        }
    }

    /**
     * Offers a metric to the queue. Non-blocking: if the queue is full,
     * the metric is dropped and {@link #droppedCount} is incremented. This
     * method is called from the request-handling thread via the
     * interceptor and must never block or throw.
     */
    public void record(RequestMetric metric) {
        boolean accepted = queue.offer(metric);
        if (accepted) {
            acceptedCount.incrementAndGet();
        } else {
            droppedCount.incrementAndGet();
            log.warn("Metric queue full; dropping metric for {} {}", metric.httpMethod(), metric.endpoint());
        }
    }

    public long getDroppedCount() {
        return droppedCount.get();
    }

    public long getAcceptedCount() {
        return acceptedCount.get();
    }

    public int getQueueSize() {
        return queue.size();
    }

    private void consumeLoop() {
        List<RequestMetric> batch = new ArrayList<>(batchSize);
        long lastFlush = System.currentTimeMillis();

        while (running.get() || !queue.isEmpty()) {
            try {
                RequestMetric metric = queue.poll(flushIntervalMillis, TimeUnit.MILLISECONDS);
                if (metric != null) {
                    batch.add(metric);
                }

                boolean batchFull = batch.size() >= batchSize;
                boolean intervalElapsed = (System.currentTimeMillis() - lastFlush) >= flushIntervalMillis;

                if (!batch.isEmpty() && (batchFull || intervalElapsed)) {
                    flushBatch(batch);
                    batch = new ArrayList<>(batchSize);
                    lastFlush = System.currentTimeMillis();
                }
            } catch (InterruptedException e) {
                // stop() was called - fall through to drain remaining queue contents below
                break;
            }
        }

        // Drain whatever is left in the queue on shutdown so we don't silently lose
        // the tail end of traffic when the application stops.
        drainRemaining(batch);
    }

    private void drainRemaining(List<RequestMetric> partialBatch) {
        List<RequestMetric> remaining = new ArrayList<>(partialBatch);
        RequestMetric metric;
        while ((metric = queue.poll()) != null) {
            remaining.add(metric);
        }
        if (!remaining.isEmpty()) {
            flushBatch(remaining);
        }
    }

    private void flushBatch(List<RequestMetric> batch) {
        try {
            sink.flush(List.copyOf(batch));
        } catch (Exception e) {
            // A flush failure must never crash the collector thread -- losing
            // one batch of monitoring data is acceptable, killing the monitor
            // because the DB hiccuped is not.
            log.error("Failed to flush batch of {} metrics; batch will be dropped", batch.size(), e);
        }
    }
}
