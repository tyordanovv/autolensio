package com.autolendio.autolendio_analytics.application.dto.model;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record ModelAnalyticsQuery(
        @NotBlank String make,
        @NotBlank String model,
        @NotBlank String generation,
        @Min(0) @Max(9999) Integer minPs,
        @Min(0) @Max(9999) Integer maxPs,
        @Min(1900) @Max(9999) Integer minYear,
        @Min(1900) @Max(9999) Integer maxYear,
        @Min(0) @Max(1_000_000) Integer minKm,
        @Min(0) @Max(1_000_000) Integer maxKm,
        String fuel
) {
    public ModelAnalyticsQuery {
        if (minPs != null && maxPs != null && minPs > maxPs)
            throw new IllegalArgumentException("minPs cannot be greater than maxPs");

        if (minYear != null && maxYear != null && minYear > maxYear)
            throw new IllegalArgumentException("minYear cannot be greater than maxYear");

        if (minKm != null && maxKm != null && minKm > maxKm)
            throw new IllegalArgumentException("minKm cannot be greater than maxKm");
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
                .minKm(minKm)
                .maxKm(maxKm)
                .engine(fuel)
                .build();
    }
}