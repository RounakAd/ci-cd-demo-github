package com.example.taskflow.api.dto;

import com.example.taskflow.service.PageResult;

import java.util.List;

/**
 * Generic envelope for paginated collections.
 *
 * <p>Never return a bare JSON array from a paginated endpoint: clients cannot tell how many
 * items exist in total, and adding metadata later would be a breaking change. The envelope
 * keeps the response self-describing.</p>
 *
 * <p>{@code PageResponse<T>} is a generic record — Jackson serialises it exactly like a plain
 * object, with {@code content} holding the typed items.</p>
 *
 * @param content       the items of the current page
 * @param page          zero-based page index
 * @param size          requested page size
 * @param totalElements total number of matching items across all pages
 * @param totalPages    total number of pages (0 when there is no data)
 * @param first         {@code true} when this is the first page
 * @param last          {@code true} when this is the last page
 * @param <T>           item type
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {

    /**
     * Converts the internal {@link PageResult} into the public representation.
     *
     * @param result  the page produced by the service
     * @param content already mapped items
     * @param <T>     item type
     * @return the API envelope
     */
    public static <T> PageResponse<T> of(PageResult<?> result, List<T> content) {
        return new PageResponse<>(
                content,
                result.page(),
                result.size(),
                result.totalElements(),
                result.totalPages(),
                result.page() == 0,
                !result.hasNext()
        );
    }
}
