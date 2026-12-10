package com.autolendio.autolendio_analytics.domain.model.admin;

import lombok.Builder;
import lombok.Value;

import java.time.Instant;
import java.time.LocalDate;

/**
 * One admin-written CRM entry about a customer, optionally recording the date they were
 * actually contacted. A customer's "last contacted" date is the maximum {@code contactedOn}
 * across their notes — deliberately derived from the log rather than stored beside it, so the
 * two can never disagree.
 */
@Value
@Builder(toBuilder = true)
public class CrmNote {

    /** Long enough for a real call summary, short enough that the column is not a dumping ground. */
    public static final int MAX_NOTE_LENGTH = 4000;

    Long id;
    /** The customer this note is about. */
    String userId;
    /** The admin who wrote it. */
    String authorUserId;
    String note;
    /** When the contact happened, or null when the entry is only a note. */
    LocalDate contactedOn;
    Instant createdAt;
    Instant updatedAt;

    public static CrmNote create(String userId, String authorUserId, String note, LocalDate contactedOn) {
        validate(note, contactedOn);

        Instant now = Instant.now();
        return CrmNote.builder()
                .userId(userId)
                .authorUserId(authorUserId)
                .note(note.trim())
                .contactedOn(contactedOn)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    /**
     * Edits stay attributed to the original author: the note is a record of who spoke to the
     * customer, and rewriting that on a typo fix would falsify the history.
     */
    public CrmNote edit(String note, LocalDate contactedOn) {
        validate(note, contactedOn);

        return toBuilder()
                .note(note.trim())
                .contactedOn(contactedOn)
                .updatedAt(Instant.now())
                .build();
    }

    private static void validate(String note, LocalDate contactedOn) {
        if (note == null || note.isBlank()) {
            throw new IllegalArgumentException("Note cannot be blank");
        }
        if (note.trim().length() > MAX_NOTE_LENGTH) {
            throw new IllegalArgumentException("Note cannot exceed " + MAX_NOTE_LENGTH + " characters");
        }
        // A future contact date is a typo, not a plan — and it would win every "last contacted"
        // comparison until the real world caught up with it.
        if (contactedOn != null && contactedOn.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Contact date cannot be in the future");
        }
    }
}
