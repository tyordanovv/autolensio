package com.autolendio.autolendio_analytics.application.dto.govdata;

/**
 * One structural shift in what Bulgaria imports: a share of used imports now against the same share in the
 * earliest complete year we have.
 *
 * @param key           HYBRID, ELECTRIC, DIESEL or OVER_10_YEARS
 * @param latestPct     share over the run's 12-month import window
 * @param baselinePct   share in {@code baselineYear}, or null when there is no earlier complete year
 */
public record MixTile(String key, double latestPct, Double baselinePct, Integer baselineYear) {
}
