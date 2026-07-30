package com.autolendio.autolendio_analytics.domain.port.out.analytics;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerSearchSummary;
import com.autolendio.autolendio_analytics.domain.model.analytics.UserAnalyticsUsage;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;

public interface UserAnalyticsUsageQueryPort {
    List<UserAnalyticsUsage> findByUserIdAndMonth(String userId, YearMonth month);
    Set<String> findUniqueModelsQueriedByUserInMonth(String userId, YearMonth month);
    int countQueriesByUserInMonth(String userId, YearMonth month);
    boolean hasUserQueriedModelInMonth(String userId, String modelKey, YearMonth month);

    /** Per-model search counts for one user. A null month covers all time. */
    List<DealerSearchSummary> findSearchSummaries(String userId, YearMonth month);

    /** Total queries per user id, across all time. Users with no queries are absent. */
    Map<String, Long> countSearchesByUser();
}