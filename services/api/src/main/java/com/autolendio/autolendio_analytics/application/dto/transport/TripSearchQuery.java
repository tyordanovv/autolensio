package com.autolendio.autolendio_analytics.application.dto.transport;

import java.time.LocalDate;

/**
 * @param fromCountry ISO-3166-1 alpha-2; null for any country
 * @param toCountry   ISO-3166-1 alpha-2; null for any country
 * @param after       only trips departing on or after this date; null or past means today
 */
public record TripSearchQuery(String fromCountry, String toCountry, LocalDate after) {}
