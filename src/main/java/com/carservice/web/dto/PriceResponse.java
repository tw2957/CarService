package com.carservice.web.dto;

import java.math.BigDecimal;

public record PriceResponse(
        BigDecimal basePrice,
        BigDecimal finalPrice
) {
}
