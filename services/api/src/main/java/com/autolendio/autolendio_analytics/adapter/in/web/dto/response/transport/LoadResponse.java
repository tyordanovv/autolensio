package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.LoadView;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record LoadResponse(
        Long id,
        String dealerName,
        String dealerCity,
        String fromCountry,
        String fromCity,
        String toCountry,
        String toCity,
        @JsonFormat(pattern = "yyyy-MM-dd", shape = JsonFormat.Shape.STRING)
        LocalDate pickupFrom,
        @JsonFormat(pattern = "yyyy-MM-dd", shape = JsonFormat.Shape.STRING)
        LocalDate pickupTo,
        String carDescription,
        Integer carYear,
        int carCount,
        /** Null means no price stated. */
        BigDecimal pricePerCar,
        boolean open,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant closedAt,
        /** How many carriers revealed the contact. Only on the dealer's own list. */
        Long contactRevealCount,
        /** Which of the carrier's trips the load fits, soonest first. Only on a carrier's list. */
        List<Long> matchingTripIds,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant createdAt,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant updatedAt
) {
    public static LoadResponse from(LoadView v) {
        return new LoadResponse(
                v.id(), v.dealerName(), v.dealerCity(),
                v.fromCountry(), v.fromCity(), v.toCountry(), v.toCity(),
                v.pickupFrom(), v.pickupTo(),
                v.carDescription(), v.carYear(), v.carCount(), v.pricePerCar(),
                v.open(), v.closedAt(), v.contactRevealCount(), v.matchingTripIds(),
                v.createdAt(), v.updatedAt());
    }
}
