package com.autolendio.autolendio_analytics.domain.model.system;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

/**
 * One automated email sent to one user — the log that makes lifecycle emails idempotent and
 * measurable. {@code (userId, emailType, dedupeKey)} is unique, so "send reminder #1 once" or
 * "at most one import-failure email per day" is a lookup, not a hope; {@code trackingToken}
 * ties the open pixel and the {@code et} click parameter back to the send.
 *
 * <p>Distinct from {@code admin_email_recipients}, which logs hand-written admin campaigns.
 */
@Getter
@Builder(toBuilder = true)
public class LifecycleEmail {

    private final String id;
    private final String userId;
    private final Type emailType;
    private final String dedupeKey;
    private final EmailCategory category;
    private final String trackingToken;
    private final Instant sentAt;
    private final Instant openedAt;
    private final Instant clickedAt;

    public static LifecycleEmail create(String userId, Type emailType, String dedupeKey, EmailCategory category) {
        return LifecycleEmail.builder()
                .id(UUID.randomUUID().toString())
                .userId(userId)
                .emailType(emailType)
                .dedupeKey(dedupeKey)
                .category(category)
                .trackingToken(UUID.randomUUID().toString().replace("-", ""))
                .sentAt(Instant.now())
                .build();
    }

    public enum Type {
        VERIFICATION_REMINDER,
        IMPORT_DONE,
        IMPORT_FAILED,
        STOREFRONT_NUDGE
    }
}
