package com.autolendio.autolendio_analytics.domain.port.out.analytics;

import com.autolendio.autolendio_analytics.domain.model.analytics.UserUsageLimit;

import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

public interface UserUsageLimitQueryPort {
    Optional<UserUsageLimit> findByUserIdAndMonth(String userId, YearMonth month);

    /** Every user's counters for one month in one query; users with no usage that month have no row. */
    List<UserUsageLimit> findAllByMonth(YearMonth month);
}
