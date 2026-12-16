package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.email.EmailTemplates;
import com.autolendio.autolendio_analytics.application.email.TrackedEmailSender;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.model.system.LifecycleEmail;
import com.autolendio.autolendio_analytics.domain.port.out.auth.EmailVerificationTokenCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.LifecycleEmailLogPort;
import com.autolendio.autolendio_analytics.infrastructure.app.AppProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VerificationReminderServiceTest {

    private static final String HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";
    private static final EmailMessage MSG = new EmailMessage("x", "s", "<p/>");

    private final UserQueryPort userQueryPort = mock(UserQueryPort.class);
    private final EmailVerificationTokenCommandPort tokenCommandPort = mock(EmailVerificationTokenCommandPort.class);
    private final LifecycleEmailLogPort logPort = mock(LifecycleEmailLogPort.class);
    private final TrackedEmailSender sender = mock(TrackedEmailSender.class);
    private final EmailTemplates templates = mock(EmailTemplates.class);

    private final VerificationReminderService service = new VerificationReminderService(userQueryPort,
            tokenCommandPort, logPort, sender, templates, new AppProperties("https://app", "https://api", "v1", "https://carrier"));

    private static User registered(Duration ago, boolean verified) {
        return User.builder()
                .id(new User.UserId("u-1")).email(new User.Email("d@example.com"))
                .passwordHash(new User.PasswordHash(HASH))
                .emailVerified(verified)
                .createdAt(Instant.now().minus(ago))
                .build();
    }

    @BeforeEach
    void setUp() {
        when(logPort.findSentAt(any(), any(), any())).thenReturn(Optional.empty());
        when(templates.verificationReminder(any(), anyString(), anyInt())).thenReturn(MSG);
    }

    @Test
    void firstReminderAfterADayWithAFreshToken() {
        when(userQueryPort.findAll()).thenReturn(List.of(registered(Duration.ofHours(26), false)));

        service.sendVerificationReminders();

        verify(tokenCommandPort).save(any());
        verify(templates).verificationReminder(any(), startsWith("https://app/verify-email?token="), eq(1));
        verify(sender).send(any(), eq(LifecycleEmail.Type.VERIFICATION_REMINDER), eq("1"), eq(MSG));
    }

    @Test
    void carrierRemindersLinkToTheCarrierApp() {
        User carrier = registered(Duration.ofHours(26), false).toBuilder().accountType(User.AccountType.CARRIER).build();
        when(userQueryPort.findAll()).thenReturn(List.of(carrier));

        service.sendVerificationReminders();

        verify(templates).verificationReminder(any(), startsWith("https://carrier/verify-email?token="), eq(1));
    }

    @Test
    void secondReminderAtThreeDaysAndTwoDaysAfterTheFirst() {
        when(userQueryPort.findAll()).thenReturn(List.of(registered(Duration.ofHours(75), false)));
        when(logPort.findSentAt("u-1", LifecycleEmail.Type.VERIFICATION_REMINDER, "1"))
                .thenReturn(Optional.of(Instant.now().minus(Duration.ofHours(49))));

        service.sendVerificationReminders();

        verify(sender).send(any(), eq(LifecycleEmail.Type.VERIFICATION_REMINDER), eq("2"), eq(MSG));
    }

    @Test
    void secondReminderWaitsForTheGapAfterTheFirst() {
        when(userQueryPort.findAll()).thenReturn(List.of(registered(Duration.ofHours(75), false)));
        when(logPort.findSentAt("u-1", LifecycleEmail.Type.VERIFICATION_REMINDER, "1"))
                .thenReturn(Optional.of(Instant.now().minus(Duration.ofHours(2))));

        service.sendVerificationReminders();

        verify(sender, never()).send(any(), any(), any(), any());
    }

    @Test
    void neverChasesVerifiedFreshOrOldRegistrations() {
        when(userQueryPort.findAll()).thenReturn(List.of(
                registered(Duration.ofHours(30), true),
                registered(Duration.ofHours(3), false),
                registered(Duration.ofDays(9), false)));

        service.sendVerificationReminders();

        verify(sender, never()).send(any(), any(), any(), any());
        verify(tokenCommandPort, never()).save(any());
    }
}
