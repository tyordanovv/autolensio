package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.AuthenticateUserCommand;
import com.autolendio.autolendio_analytics.domain.exception.auth.AuthenticationException;
import com.autolendio.autolendio_analytics.domain.exception.auth.EmailNotVerifiedException;
import com.autolendio.autolendio_analytics.domain.exception.auth.GoogleSignInRequiredException;
import com.autolendio.autolendio_analytics.domain.model.auth.EmailVerificationToken;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.auth.AuthResult;
import com.autolendio.autolendio_analytics.domain.port.in.auth.AuthenticateUserUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.EmailVerificationTokenQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class AuthenticateUserService implements AuthenticateUserUseCase {

    private final UserQueryPort userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final EmailVerificationTokenQueryPort tokenQueryPort;
    private final VerificationEmailSender verificationEmailSender;

    @Override
    public AuthResult authenticate(AuthenticateUserCommand command) {
        User user = userRepository.findByEmail(command.email())
                .orElseThrow(() -> new AuthenticationException("Invalid credentials"));

        if (!user.hasPassword()) {
            // Created through Google (or a pre-hijack password was dropped on linking). Saying so
            // reveals no more than registration's EMAIL_ALREADY_EXISTS already does.
            throw new GoogleSignInRequiredException();
        }

        if (!user.isPasswordValid(command.password(), passwordEncoder::matches)) {
            throw new AuthenticationException("Invalid credentials");
        }

        if (!user.isActive()) {
            resendVerificationEmailIfNeeded(user);
            throw new EmailNotVerifiedException();
        }

        user = userRepository.save(user.withLastLogin());

        String token = jwtTokenProvider.generateToken(user);

        return new AuthResult(
                token,
                jwtTokenProvider.getExpirationTime(),
                user.getId().value(),
                user.getEmail().value(),
                user.getAccountType()
        );
    }

    private void resendVerificationEmailIfNeeded(User user) {
        boolean hasValidToken = tokenQueryPort.findLatestByUserId(user.getId().value())
                .map(EmailVerificationToken::isValid)
                .orElse(false);

        if (hasValidToken) {
            log.info("Login blocked by unverified email, existing token still valid: userId={}", user.getId().value());
            return;
        }

        log.info("Login blocked by unverified email, issuing new verification token: userId={}", user.getId().value());
        verificationEmailSender.issueAndSend(user);
    }
}