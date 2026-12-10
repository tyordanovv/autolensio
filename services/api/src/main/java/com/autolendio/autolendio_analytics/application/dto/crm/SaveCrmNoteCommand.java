package com.autolendio.autolendio_analytics.application.dto.crm;

import java.time.LocalDate;

/**
 * @param userId       the customer the note is about (ignored on edit — a note never moves between customers)
 * @param authorUserId the admin performing the write
 * @param contactedOn  null when the entry is only a note
 */
public record SaveCrmNoteCommand(
        String userId,
        String authorUserId,
        String note,
        LocalDate contactedOn
) {}
