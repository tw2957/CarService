package com.carservice.web.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AssignMechanicRequest(
        @NotNull @Positive Long mechanicId
) {
}
