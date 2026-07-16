package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.admin;

/** A per-user row count, used for the admin dealer list. */
public interface UserCountProjection {
    String getUserId();
    Long getCount();
}
