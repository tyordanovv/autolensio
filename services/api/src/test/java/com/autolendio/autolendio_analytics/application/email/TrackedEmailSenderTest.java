package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.system.EmailCategory;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.model.system.LifecycleEmail;
import com.autolendio.autolendio_analytics.domain.port.out.system.EmailNotificationPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.LifecycleEmailLogPort;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TrackedEmailSenderTest {

    static final String HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    private final EmailNotificationPort emailPort = mock(EmailNotificationPort.class);
    private final LifecycleEmailLogPort logPort = mock(LifecycleEmailLogPort.class);
    private final TrackedEmailSender sender = new TrackedEmailSender(emailPort, logPort, EmailTestContext.ctx(), 2);

    static User user(boolean serviceNotifications) {
        return User.builder()
                .id(new User.UserId("u-1"))
                .email(new User.Email("d@example.com"))
                .passwordHash(new User.PasswordHash(HASH))
                .unsubscribeToken("unsub")
                .serviceNotifications(serviceNotifications)
                .build();
    }

    private static EmailMessage service() {
        return new EmailMessage("d@example.com", "S",
                "<html><body><a href=\"https://dashboard.autolensio.com/garage\">G</a></body></html>")
                .withCategory(EmailCategory.SERVICE);
    }

    @Test
    void sendsPersonalizesAndLogs() {
        when(logPort.findSentAt("u-1", LifecycleEmail.Type.STOREFRONT_NUDGE, "1")).thenReturn(Optional.empty());

        assertTrue(sender.send(user(true), LifecycleEmail.Type.STOREFRONT_NUDGE, "1", service()));

        ArgumentCaptor<LifecycleEmail> logged = ArgumentCaptor.forClass(LifecycleEmail.class);
        verify(logPort).save(logged.capture());
        ArgumentCaptor<EmailMessage> sent = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailPort).sendSync(sent.capture());
        assertTrue(sent.getValue().htmlBody().contains("et=" + logged.getValue().getTrackingToken()));
        assertTrue(sent.getValue().listUnsubscribeUrl().endsWith("token=unsub&list=service"));
        assertEquals(EmailCategory.SERVICE, logged.getValue().getCategory());
    }

    @Test
    void respectsTheServiceOptOut() {
        assertFalse(sender.send(user(false), LifecycleEmail.Type.STOREFRONT_NUDGE, "1", service()));
        verify(emailPort, never()).sendSync(any());
    }

    @Test
    void neverSendsTheSameEmailTwice() {
        when(logPort.findSentAt("u-1", LifecycleEmail.Type.STOREFRONT_NUDGE, "1")).thenReturn(Optional.of(Instant.now()));

        assertFalse(sender.send(user(true), LifecycleEmail.Type.STOREFRONT_NUDGE, "1", service()));
        verify(emailPort, never()).sendSync(any());
    }

    @Test
    void capsServiceEmailsPerWeekButNotTransactionalOnes() {
        when(logPort.findSentAt(any(), any(), any())).thenReturn(Optional.empty());
        when(logPort.countSince(eq("u-1"), eq(EmailCategory.SERVICE), any())).thenReturn(2L);

        assertFalse(sender.send(user(true), LifecycleEmail.Type.STOREFRONT_NUDGE, "1", service()));
        assertTrue(sender.send(user(false), LifecycleEmail.Type.IMPORT_DONE, "first",
                new EmailMessage("d@example.com", "S", "<html><body></body></html>")));
    }

    @Test
    void aFailedSendIsNotLoggedSoTheNextRunRetries() {
        when(logPort.findSentAt(any(), any(), any())).thenReturn(Optional.empty());
        doThrow(new RuntimeException("smtp down")).when(emailPort).sendSync(any());

        assertFalse(sender.send(user(true), LifecycleEmail.Type.STOREFRONT_NUDGE, "1", service()));
        verify(logPort, never()).save(any());
    }
}
