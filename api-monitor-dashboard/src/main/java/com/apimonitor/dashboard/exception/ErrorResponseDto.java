package com.apimonitor.dashboard.exception;

import java.time.Instant;
import java.util.List;

/**
 * A single, consistent error shape for every error response this API
 * returns, whether the cause is bad input validation or an unexpected
 * server error. Consistency here matters more than richness: a frontend
 * (or this project's own dashboard JS) can handle errors with one parsing
 * path instead of needing to know which endpoint returns which shape.
 */
public record ErrorResponseDto(
        Instant timestamp,
        int status,
        String error,
        String message,
        List<String> details
) {
    public static ErrorResponseDto of(int status, String error, String message) {
        return new ErrorResponseDto(Instant.now(), status, error, message, List.of());
    }

    public static ErrorResponseDto of(int status, String error, String message, List<String> details) {
        return new ErrorResponseDto(Instant.now(), status, error, message, details);
    }
}
