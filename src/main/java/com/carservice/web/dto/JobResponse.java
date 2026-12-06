package com.carservice.web.dto;

import java.math.BigDecimal;

public record JobResponse(
        Long id,
        String description,
        BigDecimal laborCost,
        BigDecimal partsCost,
        boolean completed
) {
}
