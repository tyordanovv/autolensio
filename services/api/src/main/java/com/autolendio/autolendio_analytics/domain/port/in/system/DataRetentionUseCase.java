package com.autolendio.autolendio_analytics.domain.port.in.system;

/** Deletes personal data we no longer need, on the schedule in {@code DataRetentionService}. */
public interface DataRetentionUseCase {

    /** Runs every retention rule once. */
    void purgeExpired();
}
