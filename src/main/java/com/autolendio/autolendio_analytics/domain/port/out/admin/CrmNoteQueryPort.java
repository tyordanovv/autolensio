package com.autolendio.autolendio_analytics.domain.port.out.admin;

import com.autolendio.autolendio_analytics.application.dto.crm.CrmContactSummary;
import com.autolendio.autolendio_analytics.domain.model.admin.CrmNote;

import java.util.List;
import java.util.Optional;

public interface CrmNoteQueryPort {

    /** Newest first. */
    List<CrmNote> findByUserId(String userId);

    Optional<CrmNote> findById(Long id);

    /**
     * One row per customer that has at least one note. A single grouped query rather than a
     * per-customer lookup, so the admin user list stays O(1) queries however many customers exist.
     */
    List<CrmContactSummary> summarizeAll();
}
