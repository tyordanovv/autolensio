package com.autolendio.autolendio_analytics.domain.model.govdata;

/** МВР's own new/used split. {@code ALL} is used where a table has no split (age at registration). */
public enum VehicleCondition {
    NEW,
    USED,
    /** МВР's "други" column. What it contains is unconfirmed, so no surface should present it as new or used. */
    OTHER,
    ALL
}
