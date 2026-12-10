package com.autolendio.autolendio_analytics.application.dto.govdata;

/** Registrations summed over every raw string mapped to one catalog make/model. */
public record ModelCount(String make, String model, long registrations) {
}
