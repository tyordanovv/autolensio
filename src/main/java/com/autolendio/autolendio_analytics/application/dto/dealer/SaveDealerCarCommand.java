package com.autolendio.autolendio_analytics.application.dto.dealer;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

import java.time.Instant;

@Builder
public record SaveDealerCarCommand(
        Long id,
        @NotBlank String userId,
        @NotBlank String make,
        @NotBlank String model,
        String generation,
        Integer year,
        Integer km,
        Integer ps,
        String fuelType,
        String gearbox,
        String engineSize,
        String color,
        Boolean awd,
        Integer price,
        Integer purchasePrice,
        String status,
        Instant publishedAt,
        Instant soldAt
) {}
