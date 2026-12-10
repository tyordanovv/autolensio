package com.autolendio.autolendio_analytics.application.dto.model;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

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
        String fuel,
        String gearbox,
        Boolean allWheelDrive
) {
    public ModelAnalyticsQuery {
        if (minPs != null && maxPs != null && minPs > maxPs)
            throw new IllegalArgumentException("minPs cannot be greater than maxPs");

        if (minYear != null && maxYear != null && minYear > maxYear)
            throw new IllegalArgumentException("minYear cannot be greater than maxYear");

        if (minKm != null && maxKm != null && minKm > maxKm)
            throw new IllegalArgumentException("minKm cannot be greater than maxKm");
    }

    public String getKey() {
        return String.format("%s:%s:%s", make, model, generation);
    }

    public String generateQueryFingerprint() {
        // Concatenate all fields in a consistent order
        String input = String.join(":",
                make,
                model,
                generation,
                minPs != null ? minPs.toString() : "",
                maxPs != null ? maxPs.toString() : "",
                minYear != null ? minYear.toString() : "",
                maxYear != null ? maxYear.toString() : "",
                minKm != null ? minKm.toString() : "",
                maxKm != null ? maxKm.toString() : "",
                fuel != null ? fuel : "",
                gearbox != null ? gearbox : "",
                allWheelDrive != null ? allWheelDrive.toString() : ""
        );

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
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
                .gearbox(gearbox)
                .allWheelDrive(allWheelDrive)
                .build();
    }
}
