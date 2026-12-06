package com.carservice.web.dto;

public record CarResponse(
        Long id,
        String vin,
        String brand,
        String model,
        int year,
        Long ownerId
) {
}
