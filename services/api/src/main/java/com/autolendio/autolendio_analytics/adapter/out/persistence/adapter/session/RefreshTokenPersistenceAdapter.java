package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.session;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.RefreshTokenEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.RefreshTokenJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.auth.RefreshToken;
import com.autolendio.autolendio_analytics.domain.port.out.auth.RefreshTokenCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.RefreshTokenQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class RefreshTokenPersistenceAdapter implements RefreshTokenCommandPort, RefreshTokenQueryPort {

    private final RefreshTokenJpaRepository repository;

    @Override
    public RefreshToken save(RefreshToken token) {
        return toDomain(repository.save(toEntity(token)));
    }

    @Override
    public Optional<RefreshToken> findByHash(String tokenHash) {
        return repository.findByTokenHash(tokenHash).map(RefreshTokenPersistenceAdapter::toDomain);
    }

    @Override
    public int revokeSession(String sessionId, Instant now) {
        return repository.revokeSession(sessionId, now);
    }

    @Override
    public int revokeUserSessions(String userId, Instant now) {
        return repository.revokeUserSessions(userId, now);
    }

    @Override
    public int revokeUserSessionsExcept(String userId, String keptSessionId, Instant now) {
        return repository.revokeUserSessionsExcept(userId, keptSessionId, now);
    }

    @Override
    public int deleteExpiredBefore(Instant cutoff) {
        return repository.deleteExpiredBefore(cutoff);
    }

    static RefreshTokenEntity toEntity(RefreshToken token) {
        RefreshTokenEntity entity = new RefreshTokenEntity();
        entity.setId(token.getId());
        entity.setUserId(token.getUserId());
        entity.setTokenHash(token.getTokenHash());
        entity.setSessionId(token.getSessionId());
        entity.setSessionStartedAt(token.getSessionStartedAt());
        entity.setCreatedAt(token.getCreatedAt());
        entity.setExpiresAt(token.getExpiresAt());
        entity.setRotatedAt(token.getRotatedAt());
        entity.setRevokedAt(token.getRevokedAt());
        return entity;
    }

    static RefreshToken toDomain(RefreshTokenEntity entity) {
        return RefreshToken.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .tokenHash(entity.getTokenHash())
                .sessionId(entity.getSessionId())
                .sessionStartedAt(entity.getSessionStartedAt())
                .createdAt(entity.getCreatedAt())
                .expiresAt(entity.getExpiresAt())
                .rotatedAt(entity.getRotatedAt())
                .revokedAt(entity.getRevokedAt())
                .build();
    }
}
