package com.autolendio.autolendio_analytics.application.dto.transport;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * @param dealerId the dealer posting or editing the load (on edit only checked as the owner:
 *                 a load never moves between dealers; see ManageLoadService.loadOwned)
 */
public record SaveLoadCommand(
        String dealerId,
        String fromCountry,
        String fromCity,
        String toCountry,
        String toCity,
        LocalDate pickupFrom,
        LocalDate pickupTo,
        String carDescription,
        Integer carYear,
        int carCount,
        BigDecimal pricePerCar
) {}
