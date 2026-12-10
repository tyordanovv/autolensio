package com.autolendio.autolendio_analytics.application.dto.govdata;

import java.time.LocalDate;

/**
 * One mobile.bg listing as the market-signal survival model sees it on a given as-of date.
 *
 * @param durationDays   days from listing to delisting when sold by as-of, else days listed so far
 * @param sold           a valid sale by as-of (delisted, lived at least two days)
 * @param soldInWindow   sold within the 90 days before as-of
 * @param entryDays      days the listing had already been up when the model's coverage started: it is only
 *                       observable because it survived that long (left truncation)
 * @param coverageStart  when the scraper first saw any listing of this model
 */
public record ListingObservation(String make, String model, int durationDays, boolean sold, boolean soldInWindow,
                                 int entryDays, LocalDate coverageStart) {
}
