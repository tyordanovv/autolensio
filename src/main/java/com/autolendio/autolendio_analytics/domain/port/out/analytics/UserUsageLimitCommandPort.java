package com.autolendio.autolendio_analytics.domain.port.out.analytics;

import com.autolendio.autolendio_analytics.domain.model.analytics.UserUsageLimit;

public interface UserUsageLimitCommandPort {
    UserUsageLimit save(UserUsageLimit limit);
}