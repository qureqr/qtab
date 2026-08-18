package dev.tabupgrade.gui;

import java.util.List;

/** Small immutable paginator shared by all cosmetic categories. */
final class Pagination {
    private Pagination() {
    }

    static <T> Page<T> page(List<T> entries, int requestedPage, int pageSize) {
        if (pageSize <= 0) {
            throw new IllegalArgumentException("pageSize must be positive");
        }
        int totalPages = Math.max(1, (entries.size() + pageSize - 1) / pageSize);
        int page = Math.max(0, Math.min(requestedPage, totalPages - 1));
        int from = Math.min(page * pageSize, entries.size());
        int to = Math.min(from + pageSize, entries.size());
        return new Page<>(entries.subList(from, to), page, totalPages);
    }

    record Page<T>(List<T> entries, int index, int totalPages) {
        Page {
            entries = List.copyOf(entries);
        }

        boolean hasPrevious() {
            return index > 0;
        }

        boolean hasNext() {
            return index + 1 < totalPages;
        }
    }
}
