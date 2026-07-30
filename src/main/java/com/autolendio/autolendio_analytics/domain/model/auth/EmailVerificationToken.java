package com.autolendio.autolendio_analytics.domain.model.auth;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Getter
@Builder(toBuilder = true)
public class EmailVerificationToken {

    private final TokenId id;
    private final String userId;
    private final String token;
    private final Instant expiresAt;
    private final boolean used;
    private final Instant createdAt;

    public static EmailVerificationToken create(String userId) {
        return EmailVerificationToken.builder()
                .id(TokenId.generate())
                .userId(userId)
                .token(UUID.randomUUID().toString())
                .expiresAt(Instant.now().plus(24, ChronoUnit.HOURS))
                .used(false)
                .createdAt(Instant.now())
                .build();
    }

    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }

    public boolean isValid() {
        return !used && !isExpired();
    }

    public EmailVerificationToken markUsed() {
        return this.toBuilder().used(true).build();
    }

    public record TokenId(String value) {
        public static TokenId generate() {
            return new TokenId(UUID.randomUUID().toString());
        }
    }
}
