package com.autolendio.autolendio_analytics.domain.port.out.analytics;

import com.autolendio.autolendio_analytics.domain.model.analytics.UserAnalyticsUsage;

public interface UserAnalyticsUsageCommandPort {
    UserAnalyticsUsage save(UserAnalyticsUsage usage);
}