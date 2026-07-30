package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.car;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record SetCarGenerationActiveRequest(
        @NotBlank String make,
        @NotBlank String model,
        @NotBlank String generationName,
        @NotNull Boolean active
) {}
