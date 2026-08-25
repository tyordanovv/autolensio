package com.autolendio.autolendio_analytics.application.dto.crm;

import java.time.Instant;
import java.time.LocalDate;

/**
 * One CRM note with its author resolved for display. {@code authorName}/{@code authorEmail} are
 * read live from {@code users} rather than copied onto the note, so a renamed admin does not
 * leave stale names scattered through the log.
 */
public record CrmNoteView(
        Long id,
        String userId,
        String authorUserId,
        String authorName,
        String authorEmail,
        String note,
        LocalDate contactedOn,
        Instant createdAt,
        Instant updatedAt
) {}
