package com.carservice.web.dto;

import java.math.BigDecimal;

public record ClientResponse(
        Long id,
        String name,
        String phone,
        String email,
        String companyName,
        BigDecimal laborDiscountPercent,
        BigDecimal partsDiscountPercent
) {
}
