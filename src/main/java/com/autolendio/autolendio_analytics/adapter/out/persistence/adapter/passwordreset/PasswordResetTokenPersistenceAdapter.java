package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.passwordreset;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.PasswordResetTokenEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.PasswordResetTokenJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.auth.PasswordResetToken;
import com.autolendio.autolendio_analytics.domain.port.out.auth.PasswordResetTokenCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.PasswordResetTokenQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class PasswordResetTokenPersistenceAdapter
        implements PasswordResetTokenCommandPort, PasswordResetTokenQueryPort {

    private final PasswordResetTokenJpaRepository repository;

    @Override
    public PasswordResetToken save(PasswordResetToken token) {
        PasswordResetTokenEntity entity = PasswordResetTokenEntityMapper.toEntity(token);
        return PasswordResetTokenEntityMapper.toDomain(repository.save(entity));
    }

    @Override
    public Optional<PasswordResetToken> findByToken(String token) {
        return repository.findByToken(token)
                .map(PasswordResetTokenEntityMapper::toDomain);
    }
}
