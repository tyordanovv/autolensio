package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.VerifyEmailCommand;
import com.autolendio.autolendio_analytics.domain.exception.auth.AuthenticationException;
import com.autolendio.autolendio_analytics.domain.exception.auth.EmailAlreadyVerifiedException;
import com.autolendio.autolendio_analytics.domain.exception.auth.InvalidOrExpiredTokenException;
import com.autolendio.autolendio_analytics.domain.model.auth.AuthResult;
import com.autolendio.autolendio_analytics.domain.model.auth.EmailVerificationToken;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.in.auth.VerifyEmailUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.EmailVerificationTokenCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.EmailVerificationTokenQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class VerifyEmailService implements VerifyEmailUseCase {

    private final EmailVerificationTokenQueryPort tokenQueryPort;
    private final EmailVerificationTokenCommandPort tokenCommandPort;
    private final UserQueryPort userQueryPort;
    private final JwtTokenProvider jwtTokenProvider;
    private final RegistrationImportStarter registrationImportStarter;

    @Override
    public AuthResult verifyEmail(VerifyEmailCommand command) {
        EmailVerificationToken token = tokenQueryPort.findByToken(command.token())
                .orElseThrow(InvalidOrExpiredTokenException::new);

        User user = userQueryPort.findById(token.getUserId())
                .orElseThrow(() -> new AuthenticationException("User not found"));

        if (!token.isValid()) {
            // A second click on the same link is the common case here, not an attack: tell the
            // person they are already in rather than that verification failed. Deliberately no
            // new session — the link alone must not be a reusable login.
            if (token.isUsed() && user.isEmailVerified()) {
                throw new EmailAlreadyVerifiedException();
            }
            throw new InvalidOrExpiredTokenException();
        }

        String pendingStorefrontUrl = user.getPendingStorefrontUrl();
        User verifiedUser = userQueryPort.save(user.withEmailVerified()
                .withLastLogin()
                .withPendingStorefrontUrl(null));
        tokenCommandPort.save(token.markUsed());

        log.info("Email verified: userId={}", verifiedUser.getId().value());

        if (pendingStorefrontUrl != null) {
            registrationImportStarter.startAfterCommit(verifiedUser.getId().value(), pendingStorefrontUrl);
        }

        String jwtToken = jwtTokenProvider.generateToken(verifiedUser);
        return new AuthResult(
                jwtToken,
                jwtTokenProvider.getExpirationTime(),
                verifiedUser.getId().value(),
                verifiedUser.getEmail().value(),
                verifiedUser.getAccountType(),
                nextPath(verifiedUser, pendingStorefrontUrl)
        );
    }

    /**
     * Verification is the moment onboarding either continues or stalls, so it lands the dealer on
     * the next step rather than the generic dashboard: the garage that is already loading their
     * cars, or the import dialog when they gave no storefront. Carriers have no garage.
     */
    static String nextPath(User user, String pendingStorefrontUrl) {
        if (user.isCarrier()) {
            return null;
        }
        return pendingStorefrontUrl != null ? "/garage" : "/garage?import=1";
    }

}
