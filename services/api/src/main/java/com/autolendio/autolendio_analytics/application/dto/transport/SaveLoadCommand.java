package com.autolendio.autolendio_analytics.application.dto.transport;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * @param dealerId the dealer posting or editing the load (on edit only checked as the owner:
 *                 a load never moves between dealers; see ManageLoadService.loadOwned)
 * @param cars     the car lines in the dealer's order
 */
public record SaveLoadCommand(
        String dealerId,
        String fromCountry,
        String fromCity,
        String toCountry,
        String toCity,
        LocalDate pickupFrom,
        LocalDate pickupTo,
        List<CarInput> cars,
        BigDecimal pricePerCar
) {
    /**
     * A model as the dealer writes it, its year (null when left out), how many of it and whether
     * they are drivable (required: null is refused by the domain, as a 400).
     */
    public record CarInput(String description, Integer year, int count, Boolean drivable) {}
}
