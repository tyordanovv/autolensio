package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.ResetPasswordCommand;
import com.autolendio.autolendio_analytics.application.email.EmailTemplates;
import com.autolendio.autolendio_analytics.domain.exception.auth.InvalidOrExpiredTokenException;
import com.autolendio.autolendio_analytics.domain.model.auth.PasswordResetToken;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.out.system.EmailNotificationPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.PasswordResetTokenCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.PasswordResetTokenQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ResetPasswordServiceTest {

    private static final String VALID_HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";
    private static final String NEW_HASH   = "$2a$10$M9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    @Mock private PasswordResetTokenQueryPort tokenQueryPort;
    @Mock private PasswordResetTokenCommandPort tokenCommandPort;
    @Mock private UserQueryPort userQueryPort;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private EmailNotificationPort emailNotificationPort;
    @Mock private EmailTemplates emailTemplates;
    @Mock private AuthSessionService authSessions;

    @InjectMocks private ResetPasswordService service;

    private User user(String id, String email, String firstName) {
        return User.builder()
                .id(new User.UserId(id))
                .email(new User.Email(email))
                .firstName(firstName)
                .lastName("Doe")
                .passwordHash(new User.PasswordHash(VALID_HASH))
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    private PasswordResetToken validToken(String userId) {
        return PasswordResetToken.builder()
                .id(PasswordResetToken.TokenId.generate())
                .userId(userId)
                .token("some-uuid-token")
                .expiresAt(Instant.now().plus(1, ChronoUnit.HOURS))
                .used(false)
                .createdAt(Instant.now())
                .build();
    }

    @Test
    void shouldResetPasswordWhenTokenIsValid() {
        PasswordResetToken token = validToken("u-1");
        User u = user("u-1", "alice@example.com", "Alice");

        when(tokenQueryPort.findByToken("some-uuid-token")).thenReturn(Optional.of(token));
        when(userQueryPort.findById("u-1")).thenReturn(Optional.of(u));
        when(passwordEncoder.encode("newpassword")).thenReturn(NEW_HASH);
        when(userQueryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(tokenCommandPort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.resetPassword(new ResetPasswordCommand("some-uuid-token", "newpassword"));

        verify(userQueryPort).save(any());
        verify(tokenCommandPort).save(argThat(PasswordResetToken::isUsed));
        verify(emailNotificationPort).send(any());
        verify(authSessions).endAllSessions("u-1");
    }

    @Test
    void anInvalidLinkEndsNoSession() {
        when(tokenQueryPort.findByToken("bad-token")).thenReturn(Optional.empty());

        assertThrows(InvalidOrExpiredTokenException.class,
                () -> service.resetPassword(new ResetPasswordCommand("bad-token", "newpassword")));

        verifyNoInteractions(authSessions);
    }

    @Test
    void shouldThrowWhenTokenNotFound() {
        when(tokenQueryPort.findByToken("bad-token")).thenReturn(Optional.empty());

        assertThrows(InvalidOrExpiredTokenException.class,
                () -> service.resetPassword(new ResetPasswordCommand("bad-token", "newpassword")));

        verifyNoInteractions(userQueryPort, emailNotificationPort);
    }

    @Test
    void shouldThrowWhenTokenIsExpired() {
        PasswordResetToken expired = PasswordResetToken.builder()
                .id(PasswordResetToken.TokenId.generate())
                .userId("u-1")
                .token("expired-token")
                .expiresAt(Instant.now().minus(1, ChronoUnit.HOURS))
                .used(false)
                .createdAt(Instant.now())
                .build();

        when(tokenQueryPort.findByToken("expired-token")).thenReturn(Optional.of(expired));

        assertThrows(InvalidOrExpiredTokenException.class,
                () -> service.resetPassword(new ResetPasswordCommand("expired-token", "newpassword")));

        verifyNoInteractions(userQueryPort, emailNotificationPort);
    }

    @Test
    void shouldThrowWhenTokenAlreadyUsed() {
        PasswordResetToken used = PasswordResetToken.builder()
                .id(PasswordResetToken.TokenId.generate())
                .userId("u-1")
                .token("used-token")
                .expiresAt(Instant.now().plus(1, ChronoUnit.HOURS))
                .used(true)
                .createdAt(Instant.now())
                .build();

        when(tokenQueryPort.findByToken("used-token")).thenReturn(Optional.of(used));

        assertThrows(InvalidOrExpiredTokenException.class,
                () -> service.resetPassword(new ResetPasswordCommand("used-token", "newpassword")));

        verifyNoInteractions(userQueryPort, emailNotificationPort);
    }

    @Test
    void shouldSucceedEvenWhenConfirmationEmailFails() {
        PasswordResetToken token = validToken("u-1");
        User u = user("u-1", "alice@example.com", "Alice");

        when(tokenQueryPort.findByToken("some-uuid-token")).thenReturn(Optional.of(token));
        when(userQueryPort.findById("u-1")).thenReturn(Optional.of(u));
        when(passwordEncoder.encode(anyString())).thenReturn(NEW_HASH);
        when(userQueryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(tokenCommandPort.save(any())).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("SMTP down")).when(emailNotificationPort).send(any());

        assertDoesNotThrow(() -> service.resetPassword(new ResetPasswordCommand("some-uuid-token", "newpassword")));
        verify(userQueryPort).save(any());
        verify(tokenCommandPort).save(argThat(PasswordResetToken::isUsed));
    }
}
