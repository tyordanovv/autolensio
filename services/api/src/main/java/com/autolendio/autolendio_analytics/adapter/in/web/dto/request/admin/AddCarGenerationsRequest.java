package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.admin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Builder;

import java.util.List;

@Builder
public record AddCarGenerationsRequest(
        @NotBlank String make,
        @NotBlank String model,
        @NotEmpty(message = "at least one generation is required")
        @Valid List<OnboardCarModelRequest.GenerationRequest> generations
) {}
