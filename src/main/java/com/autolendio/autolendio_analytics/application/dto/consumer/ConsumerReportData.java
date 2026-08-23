package com.autolendio.autolendio_analytics.application.dto.consumer;

import com.autolendio.autolendio_analytics.application.comparables.ComparableScope;
import com.autolendio.autolendio_analytics.application.dto.comparables.MarketPriceBand;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;

/**
 * Everything the report email needs, resolved by {@code ConsumerValuationService}:
 * the accepted slice of the shared comparables ladder, the whole-generation context,
 * and the price band derived for that slice.
 */
public record ConsumerReportData(
        ConfigStatsView sliceStats,     // stats of the accepted ladder rung
        ConfigStatsView modelStats,     // whole-generation market context
        MarketPriceBand band,           // null => not enough data anywhere, even generation-wide
        ComparableScope scope,          // which rung produced sliceStats — drives the email's scope note
        CarOfferFilterQuery sliceFilter // filter of the accepted rung (year bounds feed the scope note)
) {}
