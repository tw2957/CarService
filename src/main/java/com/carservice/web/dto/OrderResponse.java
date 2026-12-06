package com.carservice.web.dto;

import com.carservice.domain.enums.OrderPriority;
import com.carservice.domain.enums.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long id,
        String carVin,
        OrderPriority priority,
        OrderStatus status,
        Long mechanicId,
        String mechanicName,
        List<JobResponse> jobs,
        Instant createdAt,
        Instant completedAt,
        BigDecimal finalPrice
) {
    public OrderResponse {
        jobs = List.copyOf(jobs);
    }
}
