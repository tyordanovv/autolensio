package com.autolendio.autolendio_analytics.application.dto.transport;

import java.time.LocalDate;

/**
 * @param fromCountry ISO-3166-1 alpha-2
 * @param toCountry   ISO-3166-1 alpha-2
 * @param after       only trips departing on or after this date; defaults to today in the controller
 */
public record TripSearchQuery(String fromCountry, String toCountry, LocalDate after) {}
