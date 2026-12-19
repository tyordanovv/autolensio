package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.emailverification;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.EmailVerificationTokenJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.auth.EmailVerificationToken;
import com.autolendio.autolendio_analytics.domain.model.auth.TokenHash;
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

    /** {@code token} is the value from the email's link; the table holds its hash. */
    @Override
    public Optional<EmailVerificationToken> findByToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return repository.findByToken(TokenHash.of(token))
                .map(EmailVerificationTokenEntityMapper::toDomain);
    }

    @Override
    public Optional<EmailVerificationToken> findLatestByUserId(String userId) {
        return repository.findFirstByUserIdOrderByCreatedAtDesc(userId)
                .map(EmailVerificationTokenEntityMapper::toDomain);
    }
}
