package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.car;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

/**
 * newGenerationName is nullable: omit it to keep the current name and only re-span the years.
 */
@Builder
public record EditCarGenerationDetailsRequest(
        @NotBlank String make,
        @NotBlank String model,
        @NotBlank String generationName,
        String newGenerationName,
        @NotNull Integer startYear,
        Integer endYear
) {}
