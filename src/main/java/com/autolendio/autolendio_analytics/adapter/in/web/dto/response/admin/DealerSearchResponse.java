package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerSearchSummary;

import java.time.Instant;

public record DealerSearchResponse(
        String make,
        String model,
        String generation,
        long searchCount,
        Instant lastQueriedAt
) {
    public static DealerSearchResponse from(DealerSearchSummary summary) {
        return new DealerSearchResponse(
                summary.make(),
                summary.model(),
                summary.generation(),
                summary.searchCount(),
                summary.lastQueriedAt()
        );
    }
}
