package com.autolendio.autolendio_analytics.application.dto.transport;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * @param carrierId the carrier posting/editing the trip (ignored as an identity on edit — a
 *                   trip never moves between carriers; see ManageTripService.loadOwned)
 * @param stops      ordered origin → transit → destination, position implied by list order
 */
public record SaveTripCommand(
        String carrierId,
        List<TripStopInput> stops,
        LocalDate departureDate,
        int freeSpots,
        BigDecimal pricePerCar
) {
    public record TripStopInput(String countryCode, String city) {}
}
