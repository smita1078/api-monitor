package com.apimonitor.dashboard.exception;

/**
 * Thrown when a request's {@code from}/{@code to} query parameters are
 * invalid (e.g. {@code from} after {@code to}, or a window so large it
 * would force the analytics service to aggregate millions of rows
 * in-memory). Deliberately a checked-style domain exception rather than
 * a generic {@code IllegalArgumentException} so {@link GlobalExceptionHandler}
 * can map it to a 400 specifically, instead of conflating it with
 * unrelated illegal-argument cases elsewhere in the call stack.
 */
public class InvalidTimeRangeException extends RuntimeException {
    public InvalidTimeRangeException(String message) {
        super(message);
    }
}
