package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.ForgotPasswordCommand;
import com.autolendio.autolendio_analytics.application.email.EmailTemplates;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.model.auth.PasswordResetToken;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.out.system.EmailNotificationPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.PasswordResetTokenCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.app.AppProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ForgotPasswordServiceTest {

    private static final String VALID_HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    @Mock private UserQueryPort userQueryPort;
    @Mock private PasswordResetTokenCommandPort tokenCommandPort;
    @Mock private EmailNotificationPort emailNotificationPort;
    // Real values, so the tests see which app (dealer or carrier) a link opens.
    @Spy private AppProperties appProperties =
            new AppProperties("http://localhost:3000", "https://api.example.com", "v1", "http://localhost:8082");
    @Mock private EmailTemplates emailTemplates;

    @InjectMocks private ForgotPasswordService service;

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
    void shouldCreateTokenAndSendEmailWhenUserExists() {
        User u = user("u-1", "alice@example.com", "Alice");
        when(userQueryPort.findByEmail("alice@example.com")).thenReturn(Optional.of(u));
        when(tokenCommandPort.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(emailTemplates.passwordResetRequest(anyString(), anyString(), anyString()))
                .thenAnswer(inv -> new EmailMessage(inv.getArgument(0), "subj", "link: " + inv.getArgument(2)));

        service.forgotPassword(new ForgotPasswordCommand("alice@example.com"));

        verify(tokenCommandPort).save(any(PasswordResetToken.class));
        ArgumentCaptor<EmailMessage> captor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailNotificationPort).send(captor.capture());
        EmailMessage sent = captor.getValue();
        assertEquals("alice@example.com", sent.to());
        assertTrue(sent.htmlBody().contains("http://localhost:3000"));
    }

    @Test
    void carrierResetLinkOpensTheCarrierApp() {
        User carrier = user("c-1", "bob@example.com", "Bob").toBuilder().accountType(User.AccountType.CARRIER).build();
        when(userQueryPort.findByEmail("bob@example.com")).thenReturn(Optional.of(carrier));
        when(tokenCommandPort.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(emailTemplates.passwordResetRequest(anyString(), anyString(), anyString()))
                .thenAnswer(inv -> new EmailMessage(inv.getArgument(0), "subj", "link: " + inv.getArgument(2)));

        service.forgotPassword(new ForgotPasswordCommand("bob@example.com"));

        ArgumentCaptor<EmailMessage> captor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailNotificationPort).send(captor.capture());
        assertTrue(captor.getValue().htmlBody().contains("link: http://localhost:8082/reset-password?token="));
    }

    @Test
    void shouldDoNothingWhenEmailNotFound() {
        when(userQueryPort.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        service.forgotPassword(new ForgotPasswordCommand("unknown@example.com"));

        verifyNoInteractions(tokenCommandPort, emailNotificationPort);
    }

    @Test
    void shouldSucceedEvenWhenEmailFails() {
        User u = user("u-1", "alice@example.com", "Alice");
        when(userQueryPort.findByEmail("alice@example.com")).thenReturn(Optional.of(u));
        when(tokenCommandPort.save(any())).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("SMTP down")).when(emailNotificationPort).send(any());

        assertDoesNotThrow(() -> service.forgotPassword(new ForgotPasswordCommand("alice@example.com")));
        verify(tokenCommandPort).save(any());
    }
}
