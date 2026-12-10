package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.admin;

import java.time.Instant;
import java.time.LocalDate;

/** Per-customer CRM roll-up for the admin user list. */
public interface CrmContactProjection {
    String getUserId();
    Long getNoteCount();
    /** Null when the customer has notes but none of them recorded an actual contact. */
    LocalDate getLastContactedOn();
    Instant getLastNoteAt();
}
