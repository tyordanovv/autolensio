package com.autolendio.autolendio_analytics.application.dto.model;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record ModelAnalyticsQuery(
        @NotBlank String make,
        @NotBlank String model,
        @NotBlank String generation,
        @Min(0) Integer minPs,
        @Min(0) Integer maxPs,
        @Min(1900) Integer minYear,
        @Min(1900) Integer maxYear,
        String fuel
) {
    public ModelAnalyticsQuery {
        if (minPs != null && maxPs != null && minPs > maxPs)
            throw new IllegalArgumentException("minPs cannot be greater than maxPs");

        if (minYear != null && maxYear != null && minYear > maxYear)
            throw new IllegalArgumentException("minYear cannot be greater than maxYear");
    }

    public CarOfferFilterQuery toCarOfferFilterQuery() {
        return CarOfferFilterQuery.builder()
                .make(make)
                .model(model)
                .generation(generation)
                .minPs(minPs)
                .maxPs(maxPs)
                .minYear(minYear)
                .maxYear(maxYear)
                .engine(fuel)
                .build();
    }
}