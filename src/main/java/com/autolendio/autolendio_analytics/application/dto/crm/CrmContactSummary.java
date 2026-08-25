package com.autolendio.autolendio_analytics.application.dto.crm;

import java.time.Instant;
import java.time.LocalDate;

/**
 * CRM state for one customer, as shown next to them in the admin user list.
 *
 * @param lastContactedOn the newest contact date across their notes, or null when every note is
 *                        note-only — "we wrote things down but never actually reached them".
 * @param lastNoteAt      when the newest note was written, which is not the same thing.
 */
public record CrmContactSummary(
        String userId,
        long noteCount,
        LocalDate lastContactedOn,
        Instant lastNoteAt
) {}
