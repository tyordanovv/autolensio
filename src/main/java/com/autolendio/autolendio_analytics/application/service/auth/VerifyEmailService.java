package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.VerifyEmailCommand;
import com.autolendio.autolendio_analytics.domain.exception.auth.AuthenticationException;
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

    @Override
    public AuthResult verifyEmail(VerifyEmailCommand command) {
        EmailVerificationToken token = tokenQueryPort.findByToken(command.token())
                .filter(EmailVerificationToken::isValid)
                .orElseThrow(InvalidOrExpiredTokenException::new);

        User user = userQueryPort.findById(token.getUserId())
                .orElseThrow(() -> new AuthenticationException("User not found"));

        User verifiedUser = userQueryPort.save(user.withEmailVerified().withLastLogin());
        tokenCommandPort.save(token.markUsed());

        log.info("Email verified: userId={}", verifiedUser.getId().value());

        String jwtToken = jwtTokenProvider.generateToken(verifiedUser);
        return new AuthResult(
                jwtToken,
                jwtTokenProvider.getExpirationTime(),
                verifiedUser.getId().value(),
                verifiedUser.getEmail().value()
        );
    }
}
