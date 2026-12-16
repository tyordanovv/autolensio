package com.autolendio.autolendio_analytics.application.dto.transport;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * A load with its dealer resolved for display (dealership name and city read live from
 * {@code users}). The two audiences fill different parts:
 * {@code contactRevealCount} only on the dealer's own list (how many carriers asked);
 * {@code matchingTripIds} only on a carrier's list (which of their trips it fits, soonest first).
 * {@code carCount} is every line's count added up.
 */
public record LoadView(
        Long id,
        String dealerName,
        String dealerCity,
        String fromCountry,
        String fromCity,
        String toCountry,
        String toCity,
        LocalDate pickupFrom,
        LocalDate pickupTo,
        List<CarView> cars,
        int carCount,
        BigDecimal pricePerCar,
        boolean open,
        Instant closedAt,
        Long contactRevealCount,
        List<Long> matchingTripIds,
        Instant createdAt,
        Instant updatedAt
) {
    /** {@code drivable} is null only on lines saved before V48. */
    public record CarView(String description, Integer year, int count, Boolean drivable) {}
}
