package com.autolendio.autolendio_analytics.application.dto.govdata;

/** One slice of a mix (fuel, power band, region, age band): its count and its share of the whole, in percent. */
public record ShareView(String label, long registrations, double pct) {
}
