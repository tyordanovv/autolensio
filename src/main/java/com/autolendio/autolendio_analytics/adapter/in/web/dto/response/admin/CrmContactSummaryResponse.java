package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin;

import com.autolendio.autolendio_analytics.application.dto.crm.CrmContactSummary;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.Instant;
import java.time.LocalDate;

/** CRM state for one customer, for joining into the admin user list client-side. */
public record CrmContactSummaryResponse(
        String userId,
        long noteCount,
        /** Newest contact date across their notes; null when nobody has actually reached them yet. */
        LocalDate lastContactedOn,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant lastNoteAt
) {
    public static CrmContactSummaryResponse from(CrmContactSummary summary) {
        return new CrmContactSummaryResponse(
                summary.userId(),
                summary.noteCount(),
                summary.lastContactedOn(),
                summary.lastNoteAt()
        );
    }
}
