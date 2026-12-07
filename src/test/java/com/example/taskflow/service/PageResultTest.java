package com.example.taskflow.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the pagination helper, including the edge cases that would
 * otherwise throw {@code IndexOutOfBoundsException} on a hostile request.
 */
class PageResultTest {

    private static final List<String> ITEMS = List.of("a", "b", "c", "d", "e");

    @Test
    @DisplayName("first page returns the first slice")
    void firstPage() {
        PageResult<String> page = PageResult.of(ITEMS, 0, 2);

        assertThat(page.content()).containsExactly("a", "b");
        assertThat(page.totalElements()).isEqualTo(5);
        assertThat(page.totalPages()).isEqualTo(3);
        assertThat(page.hasNext()).isTrue();
    }

    @Test
    @DisplayName("last page is partial and has no next page")
    void lastPage() {
        PageResult<String> page = PageResult.of(ITEMS, 2, 2);

        assertThat(page.content()).containsExactly("e");
        assertThat(page.hasNext()).isFalse();
    }

    @Test
    @DisplayName("a page beyond the end is empty instead of an error")
    void pageBeyondEnd() {
        PageResult<String> page = PageResult.of(ITEMS, 99, 2);

        assertThat(page.content()).isEmpty();
        assertThat(page.totalElements()).isEqualTo(5);
    }

    @Test
    @DisplayName("an empty result set reports zero pages")
    void emptyResult() {
        PageResult<String> page = PageResult.of(List.of(), 0, 10);

        assertThat(page.content()).isEmpty();
        assertThat(page.totalElements()).isZero();
        assertThat(page.totalPages()).isZero();
        assertThat(page.hasNext()).isFalse();
    }

    @Test
    @DisplayName("a huge page index cannot overflow the int arithmetic")
    void hugePageIndexDoesNotOverflow() {
        // page * size would overflow a 32-bit int without the long cast.
        PageResult<String> page = PageResult.of(ITEMS, Integer.MAX_VALUE, 100);

        assertThat(page.content()).isEmpty();
    }

    @Test
    @DisplayName("a page size larger than the data returns everything")
    void sizeLargerThanData() {
        PageResult<String> page = PageResult.of(ITEMS, 0, 50);

        assertThat(page.content()).hasSize(5);
        assertThat(page.totalPages()).isEqualTo(1);
        assertThat(page.hasNext()).isFalse();
    }
}
