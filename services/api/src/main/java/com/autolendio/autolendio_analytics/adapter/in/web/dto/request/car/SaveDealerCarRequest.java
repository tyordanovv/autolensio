package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.car;

import jakarta.validation.constraints.*;
import lombok.Builder;

import java.time.Instant;

@Builder
public record SaveDealerCarRequest(
        @NotBlank String make,
        @NotBlank String model,
        String generation,
        @NotNull @Min(1900) @Max(2100) Integer year,
        @NotNull @Min(0) Integer km,
        @NotNull @Min(0) Integer ps,
        String fuelType,
        String gearbox,
        String engineSize,
        String color,
        Boolean awd,
        @NotNull @Min(0) Integer price,
        @Min(0) Integer purchasePrice,
        String status,
        Instant publishedAt,
        Instant soldAt
) {}
