package com.autolendio.autolendio_analytics.application.dto.model;

import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class CarOfferFilterQuery {
    String make;
    String model;
    String generation;
    Integer minPs;
    Integer maxPs;
    Integer minYear;
    Integer maxYear;
    Integer minKm;
    Integer maxKm;
    String engine;
    String gearbox;
    Boolean allWheelDrive;

    /**
     * Canonical cache key over ALL filter fields. Used instead of hashCode(): hash
     * collisions would silently serve one filter's rows to another, and adding fields
     * must break the key visibly rather than aliasing into old entries.
     */
    public String cacheKey() {
        return String.join(":",
                str(make), str(model), str(generation),
                str(minPs), str(maxPs),
                str(minYear), str(maxYear),
                str(minKm), str(maxKm),
                str(engine), str(gearbox), str(allWheelDrive));
    }

    private static String str(Object value) {
        return value != null ? value.toString() : "";
    }
}
