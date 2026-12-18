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
        /** The car lines in the dealer's order. */
        List<Car> cars,
        /** Every line's count added up. */
        int carCount,
        /** Null means no price stated. */
        BigDecimal pricePerCar,
        boolean open,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant closedAt,
        /** How many carriers revealed the contact. Only on the dealer's own list. */
        Long contactRevealCount,
        /**
         * The trips the load fits, soonest first: on a carrier's list which of their own trips; on
         * the dealer's own list every carrier's (empty once closed or past its pickup days).
         */
        List<Long> matchingTripIds,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant createdAt,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant updatedAt
) {
    /**
     * A model as the dealer wrote it, its year (null when left out), how many of it and whether
     * they are drivable (null only on lines saved before the dealer was asked, V48).
     */
    public record Car(String description, Integer year, int count, Boolean drivable) {}

    public static LoadResponse from(LoadView v) {
        return new LoadResponse(
                v.id(), v.dealerName(), v.dealerCity(),
                v.fromCountry(), v.fromCity(), v.toCountry(), v.toCity(),
                v.pickupFrom(), v.pickupTo(),
                v.cars().stream().map(car -> new Car(car.description(), car.year(), car.count(), car.drivable())).toList(),
                v.carCount(), v.pricePerCar(),
                v.open(), v.closedAt(), v.contactRevealCount(), v.matchingTripIds(),
                v.createdAt(), v.updatedAt());
    }
}
