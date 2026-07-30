package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.analytics;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.util.List;
import java.util.Optional;

public record ModelAnalyticsRequest(
        @NotBlank String make,
        @NotBlank String model,
        @Min(1) @Max(365) Optional<Integer> days,
        List<String> configurations
) {
    public ModelAnalyticsRequest {
        days = days.or(() -> Optional.of(90));
    }
}