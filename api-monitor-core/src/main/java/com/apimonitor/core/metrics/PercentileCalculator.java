package com.apimonitor.core.metrics;

import java.util.Arrays;
import java.util.List;

/**
 * Computes latency percentiles (P50/P95/P99) and basic descriptive statistics
 * from a collection of durations.
 *
 * <h2>Why "nearest-rank" and not interpolation</h2>
 * There are two common ways to define "the P95 latency":
 * <ol>
 *   <li><b>Nearest-rank</b>: sort the samples, take the value at index
 *       {@code ceil(p/100 * n) - 1}. Simple, used by most APM tools
 *       (this is what we use).</li>
 *   <li><b>Linear interpolation</b> (e.g. NumPy's default): interpolate
 *       between the two nearest ranks for a smoother estimate.</li>
 * </ol>
 * Nearest-rank is chosen here deliberately: it always returns an actual
 * observed value (never a synthetic interpolated number), which matters
 * when you want to say "P99 was exactly this one slow request" during
 * incident triage. The tradeoff is slightly coarser percentiles on small
 * sample sizes -- acceptable for this use case, and easy to defend in an
 * interview because it's a conscious choice, not the only option I knew.
 *
 * <p>This class is stateless and thread-safe: every method takes its input
 * data and returns a result with no shared mutable state.
 */
public final class PercentileCalculator {

    private PercentileCalculator() {
        // static utility class - no instances
    }

    /**
     * Computes the given percentile (0-100) using the nearest-rank method.
     *
     * @param durations list of latency samples in milliseconds; not mutated
     * @param percentile a value between 0 and 100 inclusive
     * @return the percentile value, or 0 if durations is empty
     */
    public static long percentile(List<Long> durations, double percentile) {
        if (durations == null || durations.isEmpty()) {
            return 0L;
        }
        if (percentile < 0 || percentile > 100) {
            throw new IllegalArgumentException("percentile must be between 0 and 100, got: " + percentile);
        }

        long[] sorted = durations.stream().mapToLong(Long::longValue).toArray();
        Arrays.sort(sorted);

        // Nearest-rank: rank = ceil(p/100 * n), 1-indexed, clamped into [1, n]
        int rank = (int) Math.ceil((percentile / 100.0) * sorted.length);
        int index = Math.max(0, Math.min(sorted.length - 1, rank - 1));
        return sorted[index];
    }

    public static long p50(List<Long> durations) {
        return percentile(durations, 50.0);
    }

    public static long p95(List<Long> durations) {
        return percentile(durations, 95.0);
    }

    public static long p99(List<Long> durations) {
        return percentile(durations, 99.0);
    }

    /**
     * @return the arithmetic mean, or 0 if durations is empty.
     */
    public static double average(List<Long> durations) {
        if (durations == null || durations.isEmpty()) {
            return 0.0;
        }
        return durations.stream().mapToLong(Long::longValue).average().orElse(0.0);
    }

    /**
     * @return fraction (0.0-1.0) of metrics whose status code is &gt;= 400.
     */
    public static double errorRate(List<Boolean> errorFlags) {
        if (errorFlags == null || errorFlags.isEmpty()) {
            return 0.0;
        }
        long errorCount = errorFlags.stream().filter(Boolean::booleanValue).count();
        return (double) errorCount / errorFlags.size();
    }
}
