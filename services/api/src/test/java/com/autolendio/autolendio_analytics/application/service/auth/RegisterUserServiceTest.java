package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.RegisterUserCommand;
import com.autolendio.autolendio_analytics.domain.exception.auth.EmailAlreadyExistsException;
import com.autolendio.autolendio_analytics.domain.exception.auth.EmailRegisteredWithGoogleException;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.app.AppProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RegisterUserServiceTest {

    private static final String TERMS = "2026-07-13-draft";
    private static final String HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    @Mock private UserQueryPort userQueryPort;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private VerificationEmailSender verificationEmailSender;
    @Mock private RegistrationNotificationSender registrationNotificationSender;

    private RegisterUserService service;

    @BeforeEach
    void setUp() {
        service = new RegisterUserService(userQueryPort, passwordEncoder, verificationEmailSender,
                registrationNotificationSender, new AppProperties("https://d.example", "https://api.example", TERMS, "https://c.example"));
    }

    private static RegisterUserCommand command(String email) {
        return new RegisterUserCommand(email, "Password123", "Ivan", "Petrov", "0888123456",
                User.AccountType.DEALER, false, null, null, null, null, null, null, TERMS, true);
    }

    private static User.UserBuilder existing() {
        return User.builder()
                .id(new User.UserId("user-1"))
                .email(new User.Email("ivan@gmail.com"))
                .accountType(User.AccountType.DEALER)
                .createdAt(Instant.now());
    }

    @Test
    void anEmailThatSignsInWithGoogleIsReportedAsSuch() {
        when(userQueryPort.findByEmailIgnoreCase("Ivan@Gmail.com"))
                .thenReturn(Optional.of(existing().googleSubject("google-sub-1").build()));

        assertThrows(EmailRegisteredWithGoogleException.class, () -> service.register(command("Ivan@Gmail.com")));
        verify(userQueryPort, never()).save(any());
    }

    @Test
    void aPasswordAccountInAnotherLetterCaseIsStillTaken() {
        when(userQueryPort.findByEmailIgnoreCase("Ivan@Gmail.com"))
                .thenReturn(Optional.of(existing().passwordHash(new User.PasswordHash(HASH)).build()));

        EmailAlreadyExistsException e = assertThrows(EmailAlreadyExistsException.class,
                () -> service.register(command("Ivan@Gmail.com")));
        assertFalse(e instanceof EmailRegisteredWithGoogleException);
        verify(userQueryPort, never()).save(any());
    }

    @Test
    void aNewEmailRegistersAndSendsTheVerificationLink() {
        when(userQueryPort.findByEmailIgnoreCase("new@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("Password123")).thenReturn(HASH);
        when(userQueryPort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.register(command("new@example.com"));

        verify(verificationEmailSender).issueAndSend(any());
        verify(registrationNotificationSender).notifyTeam(any());
    }
}
