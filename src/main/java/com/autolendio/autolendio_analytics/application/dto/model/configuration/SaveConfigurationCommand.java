package com.autolendio.autolendio_analytics.application.dto.model.configuration;

import jakarta.validation.constraints.*;
import lombok.Builder;

@Builder
public record SaveConfigurationCommand(
        Long id,
        @NotBlank String userId,
        @NotBlank @Size(min = 1, max = 100) String configurationName,
        @NotBlank String make,
        @NotBlank String model,
        @NotBlank String generation,
        @Min(0) @Max(9999) Integer minPs,
        @Min(0) @Max(9999) Integer maxPs,
        @Min(1900) @Max(9999) Integer minYear,
        @Min(1900) @Max(9999) Integer maxYear,
        @Min(0) Integer minKm,
        @Min(0) Integer maxKm,
        String fuel
) {
    public SaveConfigurationCommand {
        if (minPs != null && maxPs != null && minPs > maxPs)
            throw new IllegalArgumentException("minPs cannot be greater than maxPs");

        if (minYear != null && maxYear != null && minYear > maxYear)
            throw new IllegalArgumentException("minYear cannot be greater than maxYear");

        if (minKm != null && maxKm != null && minKm > maxKm)
            throw new IllegalArgumentException("minKm cannot be greater than maxKm");
    }
}