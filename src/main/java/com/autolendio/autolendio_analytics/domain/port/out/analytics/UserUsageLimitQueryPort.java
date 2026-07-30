package com.autolendio.autolendio_analytics.domain.port.out.analytics;

import com.autolendio.autolendio_analytics.domain.model.analytics.UserUsageLimit;

import java.time.YearMonth;
import java.util.Optional;

public interface UserUsageLimitQueryPort {
    Optional<UserUsageLimit> findByUserIdAndMonth(String userId, YearMonth month);
}