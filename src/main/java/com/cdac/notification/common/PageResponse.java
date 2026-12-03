package com.cdac.notification.common;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * A stable JSON shape for paged lists (Spring's {@code PageImpl} JSON isn't a stable contract).
 * {@code page} is zero-based.
 */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {

    public static <T> PageResponse<T> of(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
