package com.carservice.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateMechanicRequest(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 255) String specialization
) {
}
