package com.apimonitor.core.metrics;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PercentileCalculatorTest {

    @Test
    void p50_onOddSizedSortedSet_returnsMiddleValue() {
        // [10,20,30,40,50] -> P50 rank = ceil(0.5*5)=3 -> index 2 -> 30
        List<Long> durations = List.of(10L, 20L, 30L, 40L, 50L);
        assertEquals(30L, PercentileCalculator.p50(durations));
    }

    @Test
    void p95_onHundredSamples_returnsValueAt95thNearestRank() {
        List<Long> durations = new java.util.ArrayList<>();
        for (long i = 1; i <= 100; i++) {
            durations.add(i);
        }
        // rank = ceil(0.95*100) = 95 -> index 94 -> value 95
        assertEquals(95L, PercentileCalculator.p95(durations));
    }

    @Test
    void p99_onHundredSamples_returnsValueAt99thNearestRank() {
        List<Long> durations = new java.util.ArrayList<>();
        for (long i = 1; i <= 100; i++) {
            durations.add(i);
        }
        assertEquals(99L, PercentileCalculator.p99(durations));
    }

    @Test
    void percentile_unsortedInput_isSortedInternally() {
        List<Long> durations = List.of(50L, 10L, 30L, 20L, 40L);
        assertEquals(30L, PercentileCalculator.p50(durations));
    }

    @Test
    void percentile_singleElement_returnsThatElementForAnyPercentile() {
        List<Long> durations = List.of(42L);
        assertEquals(42L, PercentileCalculator.p50(durations));
        assertEquals(42L, PercentileCalculator.p95(durations));
        assertEquals(42L, PercentileCalculator.p99(durations));
    }

    @Test
    void percentile_emptyList_returnsZero() {
        assertEquals(0L, PercentileCalculator.p50(List.of()));
        assertEquals(0L, PercentileCalculator.p95(List.of()));
    }

    @Test
    void percentile_nullList_returnsZero() {
        assertEquals(0L, PercentileCalculator.percentile(null, 50.0));
    }

    @Test
    void percentile_outOfRangeValue_throws() {
        List<Long> durations = List.of(1L, 2L, 3L);
        assertThrows(IllegalArgumentException.class, () -> PercentileCalculator.percentile(durations, 101));
        assertThrows(IllegalArgumentException.class, () -> PercentileCalculator.percentile(durations, -1));
    }

    @Test
    void average_computesArithmeticMean() {
        List<Long> durations = List.of(10L, 20L, 30L);
        assertEquals(20.0, PercentileCalculator.average(durations));
    }

    @Test
    void average_emptyList_returnsZero() {
        assertEquals(0.0, PercentileCalculator.average(List.of()));
    }

    @Test
    void errorRate_computesFractionOfTrueFlags() {
        List<Boolean> flags = List.of(true, false, false, false);
        assertEquals(0.25, PercentileCalculator.errorRate(flags));
    }

    @Test
    void errorRate_noErrors_returnsZero() {
        List<Boolean> flags = List.of(false, false, false);
        assertEquals(0.0, PercentileCalculator.errorRate(flags));
    }

    @Test
    void errorRate_allErrors_returnsOne() {
        List<Boolean> flags = List.of(true, true);
        assertEquals(1.0, PercentileCalculator.errorRate(flags));
    }

    @Test
    void errorRate_emptyList_returnsZero() {
        assertEquals(0.0, PercentileCalculator.errorRate(List.of()));
    }
}
