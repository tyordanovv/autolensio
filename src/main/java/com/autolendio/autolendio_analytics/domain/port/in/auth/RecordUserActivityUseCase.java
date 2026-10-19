package com.autolendio.autolendio_analytics.domain.port.in.auth;

/** Notes that a user made an authenticated request. Cheap and throttled — called on every request. */
public interface RecordUserActivityUseCase {
    void recordActivity(String userId);
}
