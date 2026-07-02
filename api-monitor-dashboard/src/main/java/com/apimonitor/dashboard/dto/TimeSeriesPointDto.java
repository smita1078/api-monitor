package com.apimonitor.dashboard.dto;

import java.time.Instant;

/**
 * A single (timestamp, value) point feeding any of the three time-series
 * charts (request volume, latency trend, error rate trend). One generic
 * shape for all three charts keeps the frontend JS simple -- it doesn't
 * need three different parsing paths, just one {x, y}-shaped series
 * repeated with a different label and color per chart.
 */
public record TimeSeriesPointDto(
        Instant timestamp,
        double value
) {
}
