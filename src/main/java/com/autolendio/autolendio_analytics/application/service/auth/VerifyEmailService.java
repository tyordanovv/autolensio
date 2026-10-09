package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.VerifyEmailCommand;
import com.autolendio.autolendio_analytics.domain.exception.auth.AuthenticationException;
import com.autolendio.autolendio_analytics.domain.exception.auth.InvalidOrExpiredTokenException;
import com.autolendio.autolendio_analytics.domain.model.auth.AuthResult;
import com.autolendio.autolendio_analytics.domain.model.auth.EmailVerificationToken;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.in.auth.VerifyEmailUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.car.DealerOfferImportUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.EmailVerificationTokenCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.EmailVerificationTokenQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class VerifyEmailService implements VerifyEmailUseCase {

    private final EmailVerificationTokenQueryPort tokenQueryPort;
    private final EmailVerificationTokenCommandPort tokenCommandPort;
    private final UserQueryPort userQueryPort;
    private final JwtTokenProvider jwtTokenProvider;
    private final DealerOfferImportUseCase dealerOfferImportUseCase;

    @Override
    public AuthResult verifyEmail(VerifyEmailCommand command) {
        EmailVerificationToken token = tokenQueryPort.findByToken(command.token())
                .filter(EmailVerificationToken::isValid)
                .orElseThrow(InvalidOrExpiredTokenException::new);

        User user = userQueryPort.findById(token.getUserId())
                .orElseThrow(() -> new AuthenticationException("User not found"));

        String pendingStorefrontUrl = user.getPendingStorefrontUrl();
        User verifiedUser = userQueryPort.save(user.withEmailVerified()
                .withLastLogin()
                .withPendingStorefrontUrl(null));
        tokenCommandPort.save(token.markUsed());

        log.info("Email verified: userId={}", verifiedUser.getId().value());

        if (pendingStorefrontUrl != null) {
            startImportAfterCommit(verifiedUser.getId().value(), pendingStorefrontUrl);
        }

        String jwtToken = jwtTokenProvider.generateToken(verifiedUser);
        return new AuthResult(
                jwtToken,
                jwtTokenProvider.getExpirationTime(),
                verifiedUser.getId().value(),
                verifiedUser.getEmail().value(),
                verifiedUser.getAccountType()
        );
    }

    /**
     * Starts the storefront import the dealer asked for at registration. Deferred to after
     * commit because the import's worker writes users.storefront_url on its own once the scan
     * succeeds, and must not race this transaction's save of the same row.
     *
     * <p>Failure-isolated: a scraper outage or a dead link must never fail email verification.
     * The pending link is cleared either way — the dealer can rerun the import from the garage,
     * which shows its progress and outcome.
     */
    private void startImportAfterCommit(String userId, String storefrontUrl) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    dealerOfferImportUseCase.startImport(userId, storefrontUrl);
                    log.info("Started registration storefront import: userId={}, url={}", userId, storefrontUrl);
                } catch (RuntimeException e) {
                    log.warn("Could not start registration storefront import: userId={}, url={}: {}",
                            userId, storefrontUrl, e.getMessage());
                }
            }
        });
    }
}
