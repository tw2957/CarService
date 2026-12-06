package com.carservice.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record AddJobRequest(
        @NotBlank @Size(max = 255) String description,
        @NotNull @PositiveOrZero BigDecimal laborCost,
        @NotNull @PositiveOrZero BigDecimal partsCost
) {
}
