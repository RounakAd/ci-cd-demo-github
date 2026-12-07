package com.example.taskflow.service;

import java.util.List;

/**
 * Internal, framework-free pagination result.
 *
 * <p>Deliberately not Spring's {@code org.springframework.data.domain.Page}: this project has
 * no Spring Data on the classpath, and a 15-line record is easier to reason about than a
 * 60-method interface. The service returns {@code PageResult}, the controller maps it to
 * {@link com.example.taskflow.api.dto.PageResponse}.</p>
 *
 * @param content       items of the current page
 * @param page          zero-based page index
 * @param size          requested page size
 * @param totalElements total number of items that matched the filter
 * @param <T>           item type
 */
public record PageResult<T>(List<T> content, int page, int size, long totalElements) {

    /**
     * Slices a full, already-filtered list into one page.
     *
     * <p>The two {@code Math.min} calls make this safe for any input: asking for page 999 of a
     * 3-item list returns an empty page instead of throwing
     * {@code IndexOutOfBoundsException}. The multiplication is done in {@code long} so that a
     * huge page index cannot overflow an {@code int}.</p>
     *
     * @param items all matching items, in the desired order
     * @param page  zero-based page index
     * @param size  page size (already validated to be &gt;= 1)
     * @return the requested slice plus the metadata needed by the API envelope
     */
    public static <T> PageResult<T> of(List<T> items, int page, int size) {
        int from = (int) Math.min((long) page * size, items.size());
        int to = Math.min(from + size, items.size());
        return new PageResult<>(items.subList(from, to), page, size, items.size());
    }

    /**
     * @return number of pages needed to hold {@code totalElements}; {@code 0} when empty
     */
    public int totalPages() {
        if (totalElements == 0) {
            return 0;
        }
        return (int) Math.ceil((double) totalElements / size);
    }

    /**
     * @return {@code true} when another page exists after this one
     */
    public boolean hasNext() {
        return page + 1 < totalPages();
    }
}
