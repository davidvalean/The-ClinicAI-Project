package com.clinic.backend.dto;

import org.springframework.data.domain.Page;

import java.util.List;

// One page of results with a stable JSON shape (Spring's Page is not meant to be serialized directly).
// "page" starts at 0.
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }
}
