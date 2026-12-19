package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.passwordreset;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.PasswordResetTokenEntity;
import com.autolendio.autolendio_analytics.domain.model.auth.PasswordResetToken;

/** The {@code token} column holds the token's hash (V50); the token itself is never stored. */
final class PasswordResetTokenEntityMapper {

    private PasswordResetTokenEntityMapper() {}

    static PasswordResetToken toDomain(PasswordResetTokenEntity entity) {
        return PasswordResetToken.builder()
                .id(new PasswordResetToken.TokenId(entity.getId()))
                .userId(entity.getUserId())
                .tokenHash(entity.getToken())
                .expiresAt(entity.getExpiresAt())
                .used(entity.isUsed())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    static PasswordResetTokenEntity toEntity(PasswordResetToken domain) {
        PasswordResetTokenEntity entity = new PasswordResetTokenEntity();
        entity.setId(domain.getId().value());
        entity.setUserId(domain.getUserId());
        entity.setToken(domain.getTokenHash());
        entity.setExpiresAt(domain.getExpiresAt());
        entity.setUsed(domain.isUsed());
        return entity;
    }
}
