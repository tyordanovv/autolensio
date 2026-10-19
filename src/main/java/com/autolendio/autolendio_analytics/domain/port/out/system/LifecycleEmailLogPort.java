package com.autolendio.autolendio_analytics.domain.port.out.system;

import com.autolendio.autolendio_analytics.domain.model.system.EmailCategory;
import com.autolendio.autolendio_analytics.domain.model.system.LifecycleEmail;

import java.time.Instant;
import java.util.Optional;

public interface LifecycleEmailLogPort {

    /** When this exact email ({@code type} + {@code dedupeKey}) was sent to the user, if ever. */
    Optional<Instant> findSentAt(String userId, LifecycleEmail.Type type, String dedupeKey);

    boolean existsForUser(String userId, LifecycleEmail.Type type);

    /** How many emails of {@code category} the user was sent since {@code since} — the frequency cap. */
    long countSince(String userId, EmailCategory category, Instant since);

    void save(LifecycleEmail email);

    /** Records the first open; unknown tokens are ignored. Returns whether the token was known. */
    boolean markOpened(String trackingToken, Instant openedAt);

    /** Records the first click; unknown tokens are ignored. Returns whether the token was known. */
    boolean markClicked(String trackingToken, Instant clickedAt);
}
