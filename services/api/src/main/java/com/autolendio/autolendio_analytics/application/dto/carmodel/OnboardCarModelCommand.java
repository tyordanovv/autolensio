package com.autolendio.autolendio_analytics.application.dto.carmodel;

import lombok.Builder;

import java.util.List;

@Builder
public record OnboardCarModelCommand(
        String url,
        String make,
        String model,
        List<GenerationSpec> generations
) {
    @Builder
    public record GenerationSpec(
            String generationName,
            Integer startYear,
            Integer endYear,
            String imageUrl
    ) {}
}
