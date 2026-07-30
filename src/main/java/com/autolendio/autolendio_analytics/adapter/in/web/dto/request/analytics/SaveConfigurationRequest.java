package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.analytics;

import jakarta.validation.constraints.*;
import lombok.Builder;

@Builder
public record SaveConfigurationRequest(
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
) {}