package com.apimonitor.dashboard.dto;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * A trimmed, stable response shape for paginated endpoints. Spring's own
 * {@code Page<T>} is serializable directly, but exposing it as-is over the
 * wire leaks Spring Data internals (e.g. {@code pageable}, {@code sort}
 * objects with their own nested structure) into a public API contract.
 * Mapping to this explicit DTO keeps the JSON contract small, intentional,
 * and decoupled from whatever Spring Data happens to serialize today.
 */
public record PagedResponseDto<T>(
        List<T> content,
        int pageNumber,
        int pageSize,
        long totalElements,
        int totalPages,
        boolean last
) {
    public static <T> PagedResponseDto<T> from(Page<T> page) {
        return new PagedResponseDto<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isLast()
        );
    }
}
