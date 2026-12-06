package com.carservice.web.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.Year;

public record CreateCarRequest(
        @NotBlank @Size(max = 17) String vin,
        @NotBlank @Size(max = 255) String brand,
        @NotBlank @Size(max = 255) String model,
        @NotNull @Min(1886) Integer year,
        @NotNull @Positive Long ownerId
) {
    @AssertTrue(message = "must not be in the future")
    public boolean isYearNotInFuture() {
        return year == null || year <= Year.now().getValue();
    }
}
