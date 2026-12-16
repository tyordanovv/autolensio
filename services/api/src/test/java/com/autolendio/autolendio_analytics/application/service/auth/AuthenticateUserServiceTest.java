package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.AuthenticateUserCommand;
import com.autolendio.autolendio_analytics.domain.exception.auth.AuthenticationException;
import com.autolendio.autolendio_analytics.domain.exception.auth.GoogleSignInRequiredException;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.out.auth.EmailVerificationTokenQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.model.auth.AuthResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthenticateUserServiceTest {

    private static final String HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    @Mock private UserQueryPort userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuthSessionService authSessions;
    @Mock private EmailVerificationTokenQueryPort tokenQueryPort;
    @Mock private VerificationEmailSender verificationEmailSender;

    @InjectMocks private AuthenticateUserService service;

    private static User.UserBuilder activeUser() {
        return User.builder()
                .id(new User.UserId("user-1"))
                .email(new User.Email("ivan@gmail.com"))
                .accountType(User.AccountType.DEALER)
                .emailVerified(true)
                .isActive(true)
                .createdAt(Instant.now());
    }

    @Test
    void aGoogleOnlyAccountIsToldToUseGoogle() {
        when(userRepository.findByEmail("ivan@gmail.com"))
                .thenReturn(Optional.of(activeUser().googleSubject("google-sub-1").build()));

        assertThrows(GoogleSignInRequiredException.class,
                () -> service.authenticate(new AuthenticateUserCommand("ivan@gmail.com", "whatever")));
        verifyNoInteractions(passwordEncoder);
        verify(userRepository, never()).save(any());
    }

    @Test
    void aWrongPasswordIsStillAPlainAuthenticationFailure() {
        when(userRepository.findByEmail("ivan@gmail.com"))
                .thenReturn(Optional.of(activeUser().passwordHash(new User.PasswordHash(HASH)).build()));
        when(passwordEncoder.matches("wrong", HASH)).thenReturn(false);

        AuthenticationException e = assertThrows(AuthenticationException.class,
                () -> service.authenticate(new AuthenticateUserCommand("ivan@gmail.com", "wrong")));
        assertFalse(e instanceof GoogleSignInRequiredException);
    }

    @Test
    void aLinkedAccountWithAPasswordCanStillUseIt() {
        when(userRepository.findByEmail("ivan@gmail.com"))
                .thenReturn(Optional.of(activeUser().passwordHash(new User.PasswordHash(HASH)).googleSubject("google-sub-1").build()));
        when(passwordEncoder.matches("right", HASH)).thenReturn(true);
        when(userRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(authSessions.start(any(), any()))
                .thenReturn(new AuthResult("jwt", 86400, "user-1", "ivan@gmail.com", User.AccountType.DEALER));

        assertEquals("jwt", service.authenticate(new AuthenticateUserCommand("ivan@gmail.com", "right")).token());
    }
}
