package com.autolendio.autolendio_analytics.application.dto.dealer;

import com.autolendio.autolendio_analytics.domain.model.analytics.AnalyticsConfiguration;

import java.util.List;

/** One dealer's analytics: what they saved, and what they actually queried. */
public record DealerAnalyticsDetailView(
        DealerIdentity dealer,
        List<AnalyticsConfiguration> savedConfigurations,
        List<DealerSearchSummary> searches
) {}
