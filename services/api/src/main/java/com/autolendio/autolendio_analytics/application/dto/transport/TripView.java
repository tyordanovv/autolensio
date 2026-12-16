package com.autolendio.autolendio_analytics.application.dto.transport;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * A trip with its carrier resolved for display — company name/city/verified read live from
 * {@code users}, the same "resolve at read time" pattern as {@code CrmNoteView}'s author.
 * {@code contactRevealCount} is only populated for the carrier's own "Моите курсове" list
 * (null on a dealer-facing search result), and {@code carrierPhone}/{@code carrierEmail} are
 * only populated by a contact reveal — a plain search result never carries them.
 */
public record TripView(
        Long id,
        String carrierId,
        String carrierCompanyName,
        String carrierCity,
        boolean carrierVerified,
        String carrierPhone,
        String carrierEmail,
        List<TripStopView> stops,
        LocalDate departureDate,
        int freeSpots,
        int capacity,
        boolean active,
        BigDecimal pricePerCar,
        Long contactRevealCount,
        Instant createdAt,
        Instant updatedAt
) {
    public record TripStopView(int position, String countryCode, String city) {}
}
