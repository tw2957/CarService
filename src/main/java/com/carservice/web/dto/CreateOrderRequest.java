package com.carservice.web.dto;

import com.carservice.domain.enums.OrderPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateOrderRequest(
        @NotBlank @Size(max = 17) String vin,
        @NotNull OrderPriority priority
) {
}
