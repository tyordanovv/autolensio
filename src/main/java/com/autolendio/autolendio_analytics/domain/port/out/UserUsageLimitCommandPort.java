package com.autolendio.autolendio_analytics.domain.port.out;

import com.autolendio.autolendio_analytics.domain.model.UserUsageLimit;

public interface UserUsageLimitCommandPort {
    UserUsageLimit save(UserUsageLimit limit);
}