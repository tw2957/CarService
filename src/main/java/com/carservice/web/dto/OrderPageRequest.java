package com.carservice.web.dto;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class OrderPageRequest {
    private static final Set<String> SORTABLE_FIELDS = Set.of("id", "createdAt", "status", "priority");
    private static final Sort DEFAULT_SORT = Sort.by(
            Sort.Order.desc("createdAt"),
            Sort.Order.desc("id")
    );

    private OrderPageRequest() {
    }

    public static Pageable toPageable(int page, int size, String[] sortParameters, int maxPageSize) {
        if (page < 0) {
            throw new IllegalArgumentException("Page must be greater than or equal to 0");
        }
        if (size < 1) {
            throw new IllegalArgumentException("Page size must be greater than 0");
        }
        if (maxPageSize < 1) {
            throw new IllegalStateException("Maximum page size must be greater than 0");
        }

        int boundedSize = Math.min(size, maxPageSize);
        Sort sort = sortParameters == null || sortParameters.length == 0
                ? DEFAULT_SORT
                : parseSort(sortParameters);
        return PageRequest.of(page, boundedSize, sort);
    }

    private static Sort parseSort(String[] sortParameters) {
        List<Sort.Order> requestedOrders = Arrays.stream(sortParameters)
                .map(OrderPageRequest::parseOrder)
                .toList();
        boolean hasIdSort = requestedOrders.stream()
                .anyMatch(order -> order.getProperty().equals("id"));
        List<Sort.Order> stableOrders = hasIdSort
                ? requestedOrders
                : java.util.stream.Stream.concat(
                        requestedOrders.stream(),
                        java.util.stream.Stream.of(Sort.Order.desc("id"))
                ).toList();
        return Sort.by(stableOrders);
    }

    private static Sort.Order parseOrder(String parameter) {
        if (parameter == null) {
            throw new IllegalArgumentException("Sort must use an allowed field and direction");
        }

        String[] parts = parameter.split(",", -1);
        String property = parts[0].trim();
        if (parts.length > 2 || !SORTABLE_FIELDS.contains(property)) {
            throw new IllegalArgumentException("Sort field must be one of: id, createdAt, status, priority");
        }

        String direction = parts.length == 1 ? "asc" : parts[1].trim();
        return switch (direction.toLowerCase(Locale.ROOT)) {
            case "asc" -> Sort.Order.asc(property);
            case "desc" -> Sort.Order.desc(property);
            default -> throw new IllegalArgumentException("Sort direction must be 'asc' or 'desc'");
        };
    }
}
