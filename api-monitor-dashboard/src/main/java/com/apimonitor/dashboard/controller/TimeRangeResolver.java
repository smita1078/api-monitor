package com.apimonitor.dashboard.controller;

import com.apimonitor.dashboard.exception.InvalidTimeRangeException;

import java.time.Duration;
import java.time.Instant;

/**
 * Parses and validates the {@code from}/{@code to} query parameters
 * shared by every analytics endpoint. Centralized here rather than
 * repeated in each controller method, since "what counts as a valid time
 * range" is a single business rule (not negative duration, not absurdly
 * large) that every analytics endpoint must enforce identically.
 */
final class TimeRangeResolver {

    private static final Duration MAX_WINDOW = Duration.ofDays(31);
    private static final Duration DEFAULT_WINDOW = Duration.ofHours(1);

    private TimeRangeResolver() {
    }

    /**
     * @param from nullable ISO-8601 instant string; defaults to (now - 1 hour) if absent
     * @param to   nullable ISO-8601 instant string; defaults to now if absent
     */
    static TimeRange resolve(String from, String to) {
        Instant toInstant = (to != null && !to.isBlank()) ? Instant.parse(to) : Instant.now();
        Instant fromInstant = (from != null && !from.isBlank()) ? Instant.parse(from) : toInstant.minus(DEFAULT_WINDOW);

        if (fromInstant.isAfter(toInstant)) {
            throw new InvalidTimeRangeException("'from' must not be after 'to'");
        }
        if (Duration.between(fromInstant, toInstant).compareTo(MAX_WINDOW) > 0) {
            throw new InvalidTimeRangeException("Requested window exceeds the maximum allowed range of " + MAX_WINDOW.toDays() + " days");
        }

        return new TimeRange(fromInstant, toInstant);
    }

    record TimeRange(Instant from, Instant to) {
    }
}
