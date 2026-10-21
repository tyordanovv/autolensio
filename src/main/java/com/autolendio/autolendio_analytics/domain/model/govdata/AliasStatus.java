package com.autolendio.autolendio_analytics.domain.model.govdata;

public enum AliasStatus {
    /** Auto-suggested; counts toward the car model only at or above the configured confidence. */
    SUGGESTED,
    /** An admin confirmed or set the target. Always counts. */
    CONFIRMED,
    /** An admin said this raw string is not the suggested model (or not any tracked model). Never re-suggested. */
    REJECTED,
    /** The suggester found nothing. Re-tried after the catalog grows. */
    UNMATCHED;

    public boolean hasTarget() {
        return this == SUGGESTED || this == CONFIRMED;
    }
}
