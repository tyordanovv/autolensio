package com.autolendio.autolendio_analytics.domain.port.out.auth;

import com.autolendio.autolendio_analytics.domain.model.auth.User;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserQueryPort {
    Optional<User> findById(String id);
    Optional<User> findByEmail(String email);
    Optional<User> findByUnsubscribeToken(String unsubscribeToken);
    Optional<User> findByGoogleSubject(String googleSubject);
    /**
     * Case-insensitive, unlike {@link #findByEmail}: registration stores the address as typed, while
     * Google reports it in lowercase, and a case mismatch must not end up as a second account.
     * When two accounts differ only by case, the oldest wins.
     */
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmail(String email);
    User save(User user);
    List<User> findAll();
    List<User> findByIds(Collection<String> ids);
    /** Accounts created in {@code [from, to)}, oldest first. */
    List<User> findCreatedBetween(Instant from, Instant to);
}
