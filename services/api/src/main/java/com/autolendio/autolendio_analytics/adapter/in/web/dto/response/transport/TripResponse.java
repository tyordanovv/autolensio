package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.TripView;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record TripResponse(
        Long id,
        String carrierCompanyName,
        String carrierCity,
        boolean carrierVerified,
        List<TripStopResponse> stops,
        @JsonFormat(pattern = "yyyy-MM-dd", shape = JsonFormat.Shape.STRING)
        LocalDate departureDate,
        int freeSpots,
        /** Cars the transporter carries in all; freeSpots never exceeds it. */
        int capacity,
        /** False while the carrier has paused the trip (no loads match it, dealers don't find it). */
        boolean active,
        /** Null means the carrier did not state a price ("по договаряне" / negotiable). */
        BigDecimal pricePerCar,
        /** How many dealers revealed this trip's contact. Only populated on the carrier's own list. */
        Long contactRevealCount,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant createdAt,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant updatedAt
) {
    public static TripResponse from(TripView view) {
        return new TripResponse(
                view.id(),
                view.carrierCompanyName(),
                view.carrierCity(),
                view.carrierVerified(),
                view.stops().stream().map(TripStopResponse::from).toList(),
                view.departureDate(),
                view.freeSpots(),
                view.capacity(),
                view.active(),
                view.pricePerCar(),
                view.contactRevealCount(),
                view.createdAt(),
                view.updatedAt()
        );
    }
}
