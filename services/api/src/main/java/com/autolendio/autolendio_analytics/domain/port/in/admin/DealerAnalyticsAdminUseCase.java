package com.autolendio.autolendio_analytics.domain.port.in.admin;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerAnalyticsDetailView;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerAnalyticsSummaryView;

import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

/** Admin-only read access to what dealers have saved and queried. */
public interface DealerAnalyticsAdminUseCase {

    List<DealerAnalyticsSummaryView> listDealers();

    /** A null month covers all time. Empty when no such user exists. */
    Optional<DealerAnalyticsDetailView> getDealerAnalytics(String userId, YearMonth month);
}
