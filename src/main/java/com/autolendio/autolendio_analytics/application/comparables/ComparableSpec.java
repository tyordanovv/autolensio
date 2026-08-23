package com.autolendio.autolendio_analytics.application.comparables;

/**
 * One concrete car to find market comparables for — a consumer's own car on the landing
 * page, or a dealer's inventory row. Only the attributes that actually move price within a
 * generation are here: gearbox is deliberately absent, because narrowing on it as well
 * empties most slices without changing the answer as much as km and year do.
 *
 * @param year mandatory — a slice without a year bound is the whole generation
 * @param km   nullable; when null the slice carries no mileage bound
 * @param ps   nullable; when null the ladder starts at {@link ComparableScope#SPEC} without a power band
 */
public record ComparableSpec(
        String make,
        String model,
        String generation,
        int year,
        Integer km,
        Integer ps,
        String fuel,
        Boolean allWheelDrive
) {}
