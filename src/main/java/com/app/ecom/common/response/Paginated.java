package com.app.ecom.common.response;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/** A page of results. {@code page} is 1-based, matching the storefront's Paginated&lt;T&gt;. */
public record Paginated<T>(List<T> items, int page, int pageSize, long total) {

    public static <T> Paginated<T> from(Page<T> page) {
        return new Paginated<>(page.getContent(), page.getNumber() + 1, page.getSize(), page.getTotalElements());
    }

    public static <E, T> Paginated<T> from(Page<E> page, Function<E, T> mapper) {
        return from(page.map(mapper));
    }

    /** Pages an in-memory list (for small, already-filtered collections). */
    public static <T> Paginated<T> of(List<T> all, int page, int pageSize) {
        int size = Math.max(1, pageSize);
        int totalPages = Math.max(1, (all.size() + size - 1) / size);
        int current = Math.min(totalPages, Math.max(1, page));
        int from = Math.min(all.size(), (current - 1) * size);
        int to = Math.min(all.size(), from + size);
        return new Paginated<>(List.copyOf(all.subList(from, to)), current, size, all.size());
    }
}
