package com.autolendio.autolendio_analytics.application.dto.model;

import java.math.BigDecimal;

/**
 * One active listing. Supplies asking-price context, active counts, and listing age —
 * active listings never feed days-to-sell.
 *
 * @param daysListed days this listing has been live so far. Not days-to-sell: the car is
 *                   still for sale, so this is a censored observation. It backs the
 *                   long-stayer signal, which ranks a car against the live age
 *                   distribution rather than against sold cars.
 */
public record ActiveCarRaw(
        String engine,
        String gearbox,
        Integer km,
        BigDecimal lastPrice,
        Integer daysListed
) {}
