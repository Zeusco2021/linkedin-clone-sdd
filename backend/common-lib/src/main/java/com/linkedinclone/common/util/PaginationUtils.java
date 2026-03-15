package com.linkedinclone.common.util;

import com.linkedinclone.common.dto.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Utility methods for converting Spring Data {@link Page} objects to {@link PageResponse}.
 */
public final class PaginationUtils {

    private PaginationUtils() {}

    /**
     * Converts a Spring {@link Page} directly to a {@link PageResponse}.
     */
    public static <T> PageResponse<T> toPageResponse(Page<T> page) {
        return PageResponse.<T>builder()
                .content(page.getContent())
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .first(page.isFirst())
                .last(page.isLast())
                .build();
    }

    /**
     * Converts a Spring {@link Page} to a {@link PageResponse} while mapping each element.
     *
     * @param page   source page
     * @param mapper element transformation function
     */
    public static <S, T> PageResponse<T> toPageResponse(Page<S> page, Function<S, T> mapper) {
        return PageResponse.<T>builder()
                .content(page.getContent().stream().map(mapper).collect(Collectors.toList()))
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .first(page.isFirst())
                .last(page.isLast())
                .build();
    }

    /**
     * Creates a {@link Pageable} with default sort by {@code createdAt} descending.
     */
    public static Pageable pageOf(int page, int size) {
        return PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    /**
     * Creates a {@link Pageable} with a custom sort field.
     */
    public static Pageable pageOf(int page, int size, String sortBy, Sort.Direction direction) {
        return PageRequest.of(page, size, Sort.by(direction, sortBy));
    }

    /**
     * Clamps page size to a safe maximum to prevent abuse.
     */
    public static int clampSize(int size, int max) {
        return Math.min(Math.max(1, size), max);
    }
}
