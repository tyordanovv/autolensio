package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.emailverification;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.EmailVerificationTokenJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.auth.EmailVerificationToken;
import com.autolendio.autolendio_analytics.domain.port.out.auth.EmailVerificationTokenCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.EmailVerificationTokenQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class EmailVerificationTokenPersistenceAdapter
        implements EmailVerificationTokenCommandPort, EmailVerificationTokenQueryPort {

    private final EmailVerificationTokenJpaRepository repository;

    @Override
    public EmailVerificationToken save(EmailVerificationToken token) {
        var entity = EmailVerificationTokenEntityMapper.toEntity(token);
        return EmailVerificationTokenEntityMapper.toDomain(repository.save(entity));
    }

    @Override
    public Optional<EmailVerificationToken> findByToken(String token) {
        return repository.findByToken(token)
                .map(EmailVerificationTokenEntityMapper::toDomain);
    }

    @Override
    public Optional<EmailVerificationToken> findLatestByUserId(String userId) {
        return repository.findFirstByUserIdOrderByCreatedAtDesc(userId)
                .map(EmailVerificationTokenEntityMapper::toDomain);
    }
}
