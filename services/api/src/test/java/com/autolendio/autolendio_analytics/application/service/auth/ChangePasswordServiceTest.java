package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.ChangePasswordCommand;
import com.autolendio.autolendio_analytics.application.email.EmailTemplates;
import com.autolendio.autolendio_analytics.domain.exception.auth.InvalidCurrentPasswordException;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.out.system.EmailNotificationPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChangePasswordServiceTest {

    private static final String VALID_HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";
    private static final String NEW_HASH   = "$2a$10$M9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    @Mock private UserQueryPort userQueryPort;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private EmailNotificationPort emailNotificationPort;
    @Mock private EmailTemplates emailTemplates;
    @Mock private AuthSessionService authSessions;

    @InjectMocks private ChangePasswordService service;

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

    @Test
    void shouldSaveNewPasswordAndSendEmail() {
        User u = user("u-1", "john@example.com", "John");
        when(userQueryPort.findById("u-1")).thenReturn(Optional.of(u));
        when(passwordEncoder.matches(eq("old"), anyString())).thenReturn(true);
        when(passwordEncoder.encode("new")).thenReturn(NEW_HASH);
        when(userQueryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(emailTemplates.passwordChanged(eq("john@example.com"), eq("John"), any()))
                .thenReturn(new EmailMessage("john@example.com", "subj", "<p>John</p>"));

        service.changePassword(new ChangePasswordCommand("u-1", "old", "new"));

        verify(userQueryPort).save(any());
        ArgumentCaptor<EmailMessage> captor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailNotificationPort).send(captor.capture());
        EmailMessage sent = captor.getValue();
        assertEquals("john@example.com", sent.to());
        assertTrue(sent.htmlBody().contains("John"));
    }

    @Test
    void shouldThrowWhenCurrentPasswordIsWrong() {
        User u = user("u-1", "john@example.com", "John");
        when(userQueryPort.findById("u-1")).thenReturn(Optional.of(u));
        when(passwordEncoder.matches(eq("wrong"), anyString())).thenReturn(false);

        assertThrows(InvalidCurrentPasswordException.class,
                () -> service.changePassword(new ChangePasswordCommand("u-1", "wrong", "new")));

        verify(userQueryPort, never()).save(any());
        verifyNoInteractions(emailNotificationPort);
    }

    @Test
    void endsEveryOtherSessionButKeepsTheDeviceThatChangedIt() {
        when(userQueryPort.findById("u-1")).thenReturn(Optional.of(user("u-1", "john@example.com", "John")));
        when(passwordEncoder.matches(eq("old"), anyString())).thenReturn(true);
        when(passwordEncoder.encode("new")).thenReturn(NEW_HASH);
        when(userQueryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.changePassword(new ChangePasswordCommand("u-1", "old", "new", "session-1"));

        verify(authSessions).endOtherSessions("u-1", "session-1");
    }

    @Test
    void aWrongCurrentPasswordEndsNoSession() {
        when(userQueryPort.findById("u-1")).thenReturn(Optional.of(user("u-1", "john@example.com", "John")));
        when(passwordEncoder.matches(eq("wrong"), anyString())).thenReturn(false);

        assertThrows(InvalidCurrentPasswordException.class,
                () -> service.changePassword(new ChangePasswordCommand("u-1", "wrong", "new", "session-1")));

        verifyNoInteractions(authSessions);
    }

    @Test
    void shouldThrowWhenUserNotFound() {
        when(userQueryPort.findById("unknown")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class,
                () -> service.changePassword(new ChangePasswordCommand("unknown", "old", "new")));

        verifyNoInteractions(emailNotificationPort);
    }

    @Test
    void shouldSucceedEvenWhenEmailFails() {
        User u = user("u-1", "john@example.com", "John");
        when(userQueryPort.findById("u-1")).thenReturn(Optional.of(u));
        when(passwordEncoder.matches(eq("old"), anyString())).thenReturn(true);
        when(passwordEncoder.encode("new")).thenReturn(NEW_HASH);
        when(userQueryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("SMTP down")).when(emailNotificationPort).send(any());

        assertDoesNotThrow(() -> service.changePassword(new ChangePasswordCommand("u-1", "old", "new")));
        verify(userQueryPort).save(any());
    }
}
