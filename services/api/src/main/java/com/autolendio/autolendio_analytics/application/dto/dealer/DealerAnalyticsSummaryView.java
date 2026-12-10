package com.autolendio.autolendio_analytics.application.dto.dealer;

/** One row of the admin dealer list: who they are and how much analytics they have. */
public record DealerAnalyticsSummaryView(
        DealerIdentity dealer,
        long savedConfigurations,
        long totalSearches
) {}
