package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.emailverification;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.EmailVerificationTokenEntity;
import com.autolendio.autolendio_analytics.domain.model.auth.EmailVerificationToken;

/** The {@code token} column holds the token's hash (V50); the token itself is never stored. */
final class EmailVerificationTokenEntityMapper {

    private EmailVerificationTokenEntityMapper() {}

    static EmailVerificationToken toDomain(EmailVerificationTokenEntity entity) {
        return EmailVerificationToken.builder()
                .id(new EmailVerificationToken.TokenId(entity.getId()))
                .userId(entity.getUserId())
                .tokenHash(entity.getToken())
                .expiresAt(entity.getExpiresAt())
                .used(entity.isUsed())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    static EmailVerificationTokenEntity toEntity(EmailVerificationToken domain) {
        EmailVerificationTokenEntity entity = new EmailVerificationTokenEntity();
        entity.setId(domain.getId().value());
        entity.setUserId(domain.getUserId());
        entity.setToken(domain.getTokenHash());
        entity.setExpiresAt(domain.getExpiresAt());
        entity.setUsed(domain.isUsed());
        return entity;
    }
}
