package com.autolendio.autolendio_analytics.application.dto.dealer;

import java.time.Instant;

/** One make/model/generation a dealer has run analytics on, with how often and when last. */
public record DealerSearchSummary(
        String make,
        String model,
        String generation,
        long searchCount,
        Instant lastQueriedAt
) {}
