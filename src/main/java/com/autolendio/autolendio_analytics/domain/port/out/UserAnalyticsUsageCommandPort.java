package com.autolendio.autolendio_analytics.domain.port.out;

import com.autolendio.autolendio_analytics.domain.model.UserAnalyticsUsage;

public interface UserAnalyticsUsageCommandPort {
    UserAnalyticsUsage save(UserAnalyticsUsage usage);
}