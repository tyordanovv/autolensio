package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.domain.port.out.system.LifecycleEmailLogPort;
import com.autolendio.autolendio_analytics.application.dto.adminemail.AdminEmailHistoryView;
import com.autolendio.autolendio_analytics.application.dto.adminemail.SendAdminEmailCommand;
import com.autolendio.autolendio_analytics.application.dto.adminemail.SendAdminEmailResult;
import com.autolendio.autolendio_analytics.domain.model.admin.AdminEmail;
import com.autolendio.autolendio_analytics.domain.model.admin.AdminEmailRecipient;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.out.admin.AdminEmailCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.admin.AdminEmailQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminEmailServiceTest {

    private static final String VALID_HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    @Mock private UserQueryPort userQueryPort;
    @Mock private AdminEmailCommandPort commandPort;
    @Mock private AdminEmailQueryPort queryPort;
    @Mock private AdminEmailDispatcher dispatcher;
    @Mock private LifecycleEmailLogPort lifecycleEmailLogPort;

    @InjectMocks private AdminEmailService service;

    private User user(String id, String email, boolean active) {
        return user(id, email, active, true);
    }

    private User user(String id, String email, boolean active, boolean marketingConsent) {
        return User.builder()
                .id(new User.UserId(id))
                .email(new User.Email(email))
                .firstName("Test")
                .lastName("User")
                .passwordHash(new User.PasswordHash(VALID_HASH))
                .isActive(active)
                .marketingConsent(marketingConsent)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    private SendAdminEmailCommand.SendAdminEmailCommandBuilder baseCommand() {
        return SendAdminEmailCommand.builder()
                .subject("Hello")
                .htmlBody("<p>Hi</p>")
                .sentByUserId("admin-1");
    }

    @Test
    void shouldPersistPendingRecipientsAndDispatchForExplicitIds() {
        when(userQueryPort.findAll()).thenReturn(List.of(
                user("u-1", "a@example.com", true),
                user("u-2", "b@example.com", false),
                user("u-3", "c@example.com", true)));

        SendAdminEmailResult result = service.send(
                baseCommand().recipientUserIds(List.of("u-1", "u-2")).build());

        assertEquals(2, result.recipientCount());

        ArgumentCaptor<AdminEmail> emailCaptor = ArgumentCaptor.forClass(AdminEmail.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AdminEmailRecipient>> recipientsCaptor =
                ArgumentCaptor.forClass((Class) List.class);
        verify(commandPort).saveEmailWithRecipients(emailCaptor.capture(), recipientsCaptor.capture());

        AdminEmail email = emailCaptor.getValue();
        assertEquals("Hello", email.getSubject());
        assertEquals("admin-1", email.getSentByUserId());
        assertEquals(result.emailId(), email.getId());

        List<AdminEmailRecipient> recipients = recipientsCaptor.getValue();
        assertEquals(2, recipients.size());
        assertTrue(recipients.stream().allMatch(r ->
                r.getStatus() == AdminEmailRecipient.DeliveryStatus.PENDING));
        assertTrue(recipients.stream().allMatch(r -> r.getAdminEmailId().equals(email.getId())));
        // explicit ids may target inactive users too
        assertTrue(recipients.stream().anyMatch(r -> r.getRecipientEmail().equals("b@example.com")));

        verify(dispatcher).dispatch(email.getId(), "Hello", "<p>Hi</p>");
    }

    @Test
    void shouldSendOnlyToActiveUsersInAllActiveMode() {
        when(userQueryPort.findAll()).thenReturn(List.of(
                user("u-1", "a@example.com", true),
                user("u-2", "b@example.com", false)));

        SendAdminEmailResult result = service.send(baseCommand().sendToAllActive(true).build());

        assertEquals(1, result.recipientCount());
        verify(dispatcher).dispatch(anyString(), eq("Hello"), eq("<p>Hi</p>"));
    }

    @Test
    void shouldRejectWhenNeitherRecipientModeGiven() {
        assertThrows(IllegalArgumentException.class,
                () -> service.send(baseCommand().build()));
        verifyNoInteractions(commandPort, dispatcher);
    }

    @Test
    void shouldRejectWhenBothRecipientModesGiven() {
        assertThrows(IllegalArgumentException.class,
                () -> service.send(baseCommand()
                        .recipientUserIds(List.of("u-1"))
                        .sendToAllActive(true)
                        .build()));
        verifyNoInteractions(commandPort, dispatcher);
    }

    @Test
    void shouldRejectUnknownUserIds() {
        when(userQueryPort.findAll()).thenReturn(List.of(user("u-1", "a@example.com", true)));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.send(baseCommand().recipientUserIds(List.of("u-1", "u-missing")).build()));

        assertTrue(ex.getMessage().contains("u-missing"));
        verify(commandPort, never()).saveEmailWithRecipients(any(), anyList());
        verifyNoInteractions(dispatcher);
    }

    @Test
    void shouldRejectWhenNoActiveUsers() {
        when(userQueryPort.findAll()).thenReturn(List.of(user("u-1", "a@example.com", false)));

        assertThrows(IllegalArgumentException.class,
                () -> service.send(baseCommand().sendToAllActive(true).build()));
    }

    @Test
    void shouldExcludeOptedOutRecipientsEvenWhenExplicitlyTargeted() {
        when(userQueryPort.findAll()).thenReturn(List.of(
                user("u-1", "a@example.com", true, true),
                user("u-2", "b@example.com", true, false)));

        SendAdminEmailResult result = service.send(
                baseCommand().recipientUserIds(List.of("u-1", "u-2")).build());

        assertEquals(1, result.recipientCount());
    }

    @Test
    void shouldRejectWhenAllTargetedRecipientsOptedOut() {
        when(userQueryPort.findAll()).thenReturn(List.of(user("u-1", "a@example.com", true, false)));

        assertThrows(IllegalArgumentException.class,
                () -> service.send(baseCommand().recipientUserIds(List.of("u-1")).build()));
    }

    @Test
    void shouldAssembleHistoryWithRecipientsAndSenderEmail() {
        AdminEmail email = AdminEmail.builder()
                .id("e-1").subject("Hello").bodyHtml("<p>Hi</p>")
                .sentByUserId("admin-1").createdAt(Instant.now())
                .build();
        Instant openedAt = Instant.now();
        AdminEmailRecipient sentAndOpened = AdminEmailRecipient.builder()
                .id("r-1").adminEmailId("e-1").userId("u-1").recipientEmail("a@example.com")
                .status(AdminEmailRecipient.DeliveryStatus.SENT)
                .trackingToken("tok1").sentAt(Instant.now()).openedAt(openedAt)
                .build();
        AdminEmailRecipient failed = AdminEmailRecipient.builder()
                .id("r-2").adminEmailId("e-1").userId("u-2").recipientEmail("b@example.com")
                .status(AdminEmailRecipient.DeliveryStatus.FAILED)
                .errorMessage("SMTP down").trackingToken("tok2").sentAt(Instant.now())
                .build();

        when(queryPort.findAllOrderByCreatedAtDesc()).thenReturn(List.of(email));
        when(queryPort.findRecipientsByEmailIds(List.of("e-1")))
                .thenReturn(List.of(sentAndOpened, failed));
        when(userQueryPort.findAll()).thenReturn(List.of(user("admin-1", "admin@example.com", true)));

        List<AdminEmailHistoryView> history = service.getHistory();

        assertEquals(1, history.size());
        AdminEmailHistoryView view = history.get(0);
        assertEquals("admin@example.com", view.senderEmail());
        assertEquals(2, view.recipients().size());

        AdminEmailHistoryView.RecipientView opened = view.recipients().stream()
                .filter(r -> r.userId().equals("u-1")).findFirst().orElseThrow();
        assertEquals(AdminEmailRecipient.DeliveryStatus.SENT, opened.status());
        assertEquals(openedAt, opened.openedAt());

        AdminEmailHistoryView.RecipientView failedView = view.recipients().stream()
                .filter(r -> r.userId().equals("u-2")).findFirst().orElseThrow();
        assertEquals(AdminEmailRecipient.DeliveryStatus.FAILED, failedView.status());
        assertEquals("SMTP down", failedView.errorMessage());
        assertNull(failedView.openedAt());
    }

    @Test
    void shouldReturnEmptyHistoryWithoutFurtherQueries() {
        when(queryPort.findAllOrderByCreatedAtDesc()).thenReturn(List.of());

        assertTrue(service.getHistory().isEmpty());

        verify(queryPort, never()).findRecipientsByEmailIds(any());
        verifyNoInteractions(userQueryPort);
    }

    @Test
    void shouldDelegateTrackOpenToCommandPort() {
        service.trackOpen("some-token");

        verify(commandPort).markOpenedIfFirst(eq("some-token"), any(Instant.class));
    }
}
