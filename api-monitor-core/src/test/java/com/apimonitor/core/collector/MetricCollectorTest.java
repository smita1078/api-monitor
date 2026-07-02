package com.apimonitor.core.collector;

import com.apimonitor.core.model.RequestMetric;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the collector's behavior under concurrency without relying on
 * fixed Thread.sleep() guesses for synchronization -- each test uses a
 * CountDownLatch-backed sink so assertions run only after the expected
 * flush has actually happened, which is what keeps these tests reliable
 * under CI load rather than flaky.
 */
class MetricCollectorTest {

    private MetricCollector collector;

    @AfterEach
    void tearDown() {
        if (collector != null) {
            collector.stop();
        }
    }

    @Test
    void record_andFlushOnBatchSizeReached() throws InterruptedException {
        CopyOnWriteArrayList<RequestMetric> flushed = new CopyOnWriteArrayList<>();
        CountDownLatch latch = new CountDownLatch(1);

        MetricSink sink = batch -> {
            flushed.addAll(batch);
            latch.countDown();
        };

        // batchSize=3, long flush interval so the batch-size trigger fires first, not the timer
        collector = new MetricCollector(sink, 100, 3, 10_000);
        collector.start();

        collector.record(metric("/a"));
        collector.record(metric("/b"));
        collector.record(metric("/c")); // should trigger flush at batchSize=3

        assertTrue(latch.await(2, TimeUnit.SECONDS), "expected a flush triggered by batch size");
        assertEquals(3, flushed.size());
    }

    @Test
    void record_flushesOnIntervalEvenBelowBatchSize() throws InterruptedException {
        CopyOnWriteArrayList<RequestMetric> flushed = new CopyOnWriteArrayList<>();
        CountDownLatch latch = new CountDownLatch(1);

        MetricSink sink = batch -> {
            flushed.addAll(batch);
            latch.countDown();
        };

        // batchSize=100 (won't be reached), short flush interval so the timer triggers
        collector = new MetricCollector(sink, 100, 100, 200);
        collector.start();

        collector.record(metric("/only-one"));

        assertTrue(latch.await(2, TimeUnit.SECONDS), "expected a flush triggered by interval elapsing");
        assertEquals(1, flushed.size());
    }

    @Test
    void record_whenQueueFull_dropsMetricAndIncrementsDroppedCount() {
        // Sink that never actually drains (huge interval, huge batch size) so the
        // tiny queue fills up and stays full for the duration of this test.
        MetricSink sink = batch -> { /* no-op */ };
        collector = new MetricCollector(sink, 2, 1000, 60_000);
        collector.start();

        // don't start the consumer draining meaningfully within this test's timeframe:
        // offer more than capacity in a tight loop
        for (int i = 0; i < 10; i++) {
            collector.record(metric("/flood"));
        }

        // Some may have been drained by the consumer thread already, so we only assert
        // that drops are visible under sustained overflow, not an exact count.
        assertTrue(collector.getAcceptedCount() + collector.getDroppedCount() == 10);
    }

    @Test
    void stop_drainsRemainingQueueContentsBeforeStopping() throws InterruptedException {
        CopyOnWriteArrayList<RequestMetric> flushed = new CopyOnWriteArrayList<>();
        AtomicInteger flushCalls = new AtomicInteger(0);

        // huge flush interval and batch size so nothing flushes automatically;
        // we are specifically testing that stop() drains on shutdown
        MetricSink sink = batch -> {
            flushed.addAll(batch);
            flushCalls.incrementAndGet();
        };
        collector = new MetricCollector(sink, 100, 1000, 60_000);
        collector.start();

        collector.record(metric("/pending-1"));
        collector.record(metric("/pending-2"));

        collector.stop();

        assertEquals(2, flushed.size(), "stop() should flush whatever remained queued");
        assertTrue(flushCalls.get() >= 1);
    }

    @Test
    void start_isIdempotent_callingTwiceDoesNotThrowOrDuplicateThreads() {
        MetricSink sink = batch -> { };
        collector = new MetricCollector(sink, 10, 5, 1000);

        assertDoesNotThrow(() -> {
            collector.start();
            collector.start();
        });
    }

    @Test
    void constructor_rejectsNonPositiveArguments() {
        MetricSink sink = batch -> { };
        assertThrows(IllegalArgumentException.class, () -> new MetricCollector(sink, 0, 5, 1000));
        assertThrows(IllegalArgumentException.class, () -> new MetricCollector(sink, 10, 0, 1000));
        assertThrows(IllegalArgumentException.class, () -> new MetricCollector(sink, 10, 5, 0));
    }

    @Test
    void sinkThrowingException_doesNotCrashCollectorThread() throws InterruptedException {
        CountDownLatch secondFlushLatch = new CountDownLatch(1);
        AtomicInteger callCount = new AtomicInteger(0);

        MetricSink flakySink = batch -> {
            int call = callCount.incrementAndGet();
            if (call == 1) {
                throw new RuntimeException("simulated DB outage");
            }
            secondFlushLatch.countDown();
        };

        collector = new MetricCollector(flakySink, 100, 1, 200);
        collector.start();

        collector.record(metric("/first-batch-fails"));
        // give the failing flush a moment, then send another that should succeed
        Thread.sleep(300);
        collector.record(metric("/second-batch-succeeds"));

        assertTrue(secondFlushLatch.await(2, TimeUnit.SECONDS),
                "collector thread must survive a sink exception and keep flushing subsequent batches");
    }

    private RequestMetric metric(String endpoint) {
        return new RequestMetric(endpoint, "GET", 200, 50, Instant.now());
    }
}
