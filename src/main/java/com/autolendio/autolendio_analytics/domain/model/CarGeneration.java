package com.autolendio.autolendio_analytics.domain.model;

public record CarGeneration(
        String make,
        String model,
        String generationName,
        Integer startYear,
        Integer endYear,
        boolean active
) {
    /**
     * Factory for a generation about to be persisted. make/model are expected to already
     * be in canonical casing (the onboarding service snaps them to the casing stored in
     * car_generations); this only trims and enforces the invariants the DB cannot. New
     * generations are created active.
     */
    public static CarGeneration create(String make, String model, String generationName,
                                       Integer startYear, Integer endYear) {
        if (make == null || make.isBlank()) {
            throw new IllegalArgumentException("Make cannot be blank");
        }
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("Model cannot be blank");
        }
        if (generationName == null || generationName.isBlank()) {
            throw new IllegalArgumentException("Generation name cannot be blank");
        }
        if (startYear == null) {
            throw new IllegalArgumentException("Start year is required");
        }
        if (endYear != null && endYear < startYear) {
            throw new IllegalArgumentException(
                    "End year (%d) cannot be before start year (%d)".formatted(endYear, startYear));
        }
        return new CarGeneration(make.trim(), model.trim(), generationName.trim(), startYear, endYear, true);
    }
}
