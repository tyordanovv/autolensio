package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.domain.model.admin.AdminEmailRecipient;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.port.out.admin.AdminEmailCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.admin.AdminEmailQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.EmailNotificationPort;
import com.autolendio.autolendio_analytics.application.email.EmailContext;
import com.autolendio.autolendio_analytics.domain.model.system.EmailCategory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminEmailDispatcherTest {

    private static final String VALID_HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    @Mock private EmailNotificationPort emailNotificationPort;
    @Mock private AdminEmailCommandPort commandPort;
    @Mock private AdminEmailQueryPort queryPort;
    @Mock private UserQueryPort userQueryPort;
    @Spy private EmailContext emailContext = new EmailContext(
            "", "http://localhost:3000", "https://autolensio.com", "http://localhost:8081", "", "", "");

    @InjectMocks private AdminEmailDispatcher dispatcher;

    private AdminEmailRecipient recipient(String id, String email, String token) {
        return AdminEmailRecipient.builder()
                .id(id)
                .adminEmailId("e-1")
                .userId("u-" + id)
                .recipientEmail(email)
                .status(AdminEmailRecipient.DeliveryStatus.PENDING)
                .trackingToken(token)
                .build();
    }

    private User userWithUnsubscribeToken(String userId, String unsubscribeToken) {
        return User.builder()
                .id(new User.UserId(userId))
                .email(new User.Email("u@example.com"))
                .firstName("Test")
                .lastName("User")
                .passwordHash(new User.PasswordHash(VALID_HASH))
                .unsubscribeToken(unsubscribeToken)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    @Test
    void shouldMarkRecipientsSentAndEmbedTrackingPixel() {
        when(queryPort.findPendingRecipients("e-1")).thenReturn(List.of(
                recipient("r-1", "a@example.com", "tok1")));
        when(userQueryPort.findByIds(any())).thenReturn(List.of(
                userWithUnsubscribeToken("u-r-1", "unsub1")));

        dispatcher.dispatch("e-1", "Hello", "<p>Hi</p>");

        ArgumentCaptor<EmailMessage> captor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailNotificationPort).sendSync(captor.capture());
        EmailMessage sent = captor.getValue();
        assertEquals("a@example.com", sent.to());
        assertEquals("Hello", sent.subject());
        assertTrue(sent.htmlBody().contains("http://localhost:8081/api/public/email-tracking/tok1"));
        assertTrue(sent.htmlBody().contains("http://localhost:3000/email-preferences?token=unsub1"));
        assertEquals(EmailCategory.MARKETING, sent.category());
        assertEquals("http://localhost:8081/api/public/email-preferences/unsubscribe?token=unsub1&list=marketing",
                sent.listUnsubscribeUrl());

        verify(commandPort).markRecipientSent(eq("r-1"), any(Instant.class));
        verify(commandPort, never()).markRecipientFailed(anyString(), any(), anyString());
    }

    @Test
    void shouldMarkFailedAndContinueWithRemainingRecipients() {
        when(queryPort.findPendingRecipients("e-1")).thenReturn(List.of(
                recipient("r-1", "a@example.com", "tok1"),
                recipient("r-2", "b@example.com", "tok2"),
                recipient("r-3", "c@example.com", "tok3")));
        when(userQueryPort.findByIds(any())).thenReturn(List.of());
        doAnswer(inv -> {
            EmailMessage msg = inv.getArgument(0);
            if (msg.to().equals("b@example.com")) {
                throw new RuntimeException("Email delivery failed");
            }
            return null;
        }).when(emailNotificationPort).sendSync(any(EmailMessage.class));

        dispatcher.dispatch("e-1", "Hello", "<p>Hi</p>");

        verify(commandPort).markRecipientSent(eq("r-1"), any(Instant.class));
        verify(commandPort).markRecipientFailed(eq("r-2"), any(Instant.class), eq("Email delivery failed"));
        verify(commandPort).markRecipientSent(eq("r-3"), any(Instant.class));
    }

    @Test
    void brandedCampaignKeepsItsOwnFooterAndGetsTheRecipientsTokenAndClickTag() {
        when(queryPort.findPendingRecipients("e-1")).thenReturn(List.of(recipient("r-1", "a@example.com", "tok1")));
        when(userQueryPort.findByIds(any())).thenReturn(List.of(userWithUnsubscribeToken("u-r-1", "unsub1")));
        String branded = "<html><body><a href=\"http://localhost:3000/garage?utm_source=email\">G</a>"
                + "<a href=\"http://localhost:3000/email-preferences?token={{unsubscribeToken}}\">P</a></body></html>";

        dispatcher.dispatch("e-1", "Hello", branded);

        ArgumentCaptor<EmailMessage> captor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailNotificationPort).sendSync(captor.capture());
        String html = captor.getValue().htmlBody();
        assertTrue(html.contains("email-preferences?token=unsub1\""));
        assertTrue(html.contains("/garage?utm_source=email&amp;et=tok1\""));
        assertFalse(html.contains("Управление на имейл известията"), "no second, legacy footer");
    }

    @Test
    void shouldInsertUnsubscribeFooterBeforeClosingBodyTag() {
        String html = "<html><body><p>Hi</p></body></html>";

        String result = AdminEmailDispatcher.appendUnsubscribeFooter(html, "http://x/email-preferences?token=tok");

        assertTrue(result.contains("href=\"http://x/email-preferences?token=tok\""));
        assertTrue(result.indexOf("<a href") < result.indexOf("</body>"));
    }
}
