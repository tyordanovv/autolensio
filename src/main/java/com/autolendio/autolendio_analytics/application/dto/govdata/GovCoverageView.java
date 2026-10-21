package com.autolendio.autolendio_analytics.application.dto.govdata;

import java.time.LocalDate;
import java.util.List;

/**
 * How much of the official first-registration volume our car models account for.
 *
 * @param mappedPct    share of new+used registrations whose raw string counts toward a catalog model
 * @param confirmedPct the part of the total an admin has confirmed, rather than auto-accepted
 * @param topUnmapped  largest raw strings not counting toward any model: the review queue
 */
public record GovCoverageView(
        LocalDate fromMonth,
        LocalDate toMonth,
        long totalRegistrations,
        long mappedRegistrations,
        double mappedPct,
        double confirmedPct,
        List<RawModelVolume> topUnmapped
) {
}
