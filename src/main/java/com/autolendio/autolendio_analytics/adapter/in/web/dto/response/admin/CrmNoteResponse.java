package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin;

import com.autolendio.autolendio_analytics.application.dto.crm.CrmNoteView;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.Instant;
import java.time.LocalDate;

public record CrmNoteResponse(
        Long id,
        String userId,
        String authorUserId,
        /** Author's display name, or null when they have no name on file. */
        String authorName,
        String authorEmail,
        String note,
        /** Null when the entry is only a note and records no actual contact. */
        LocalDate contactedOn,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant createdAt,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant updatedAt
) {
    public static CrmNoteResponse from(CrmNoteView view) {
        return new CrmNoteResponse(
                view.id(),
                view.userId(),
                view.authorUserId(),
                view.authorName(),
                view.authorEmail(),
                view.note(),
                view.contactedOn(),
                view.createdAt(),
                view.updatedAt()
        );
    }
}
