package com.autolendio.autolendio_analytics.application.service.lifecycle;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportPhase;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportStatusView;
import com.autolendio.autolendio_analytics.application.email.GarageEmailTemplates;
import com.autolendio.autolendio_analytics.application.email.TrackedEmailSender;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.model.system.LifecycleEmail;
import com.autolendio.autolendio_analytics.domain.port.in.car.DealerOfferImportUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.DealerCarQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.LifecycleEmailLogPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StorefrontNudgeServiceTest {

    private static final String HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";
    private static final EmailMessage MSG = new EmailMessage("x", "s", "<p/>");

    private final UserQueryPort userQueryPort = mock(UserQueryPort.class);
    private final DealerOfferImportUseCase importUseCase = mock(DealerOfferImportUseCase.class);
    private final DealerCarQueryPort dealerCarQueryPort = mock(DealerCarQueryPort.class);
    private final LifecycleEmailLogPort logPort = mock(LifecycleEmailLogPort.class);
    private final TrackedEmailSender sender = mock(TrackedEmailSender.class);
    private final GarageEmailTemplates templates = mock(GarageEmailTemplates.class);

    private StorefrontNudgeService service(boolean founderNudge) {
        return new StorefrontNudgeService(userQueryPort, importUseCase, dealerCarQueryPort, logPort, sender, templates,
                founderNudge);
    }

    private static User dealer(Duration verifiedAgo) {
        return User.builder()
                .id(new User.UserId("u-1")).email(new User.Email("d@example.com"))
                .passwordHash(new User.PasswordHash(HASH)).firstName("Иван")
                .accountType(User.AccountType.DEALER)
                .emailVerified(true).isActive(true).serviceNotifications(true)
                .emailVerifiedAt(Instant.now().minus(verifiedAgo))
                .build();
    }

    @BeforeEach
    void emptyGarage() {
        when(importUseCase.getImportStatus("u-1")).thenReturn(DealerImportStatusView.none());
        when(importUseCase.getImportedOffers("u-1")).thenReturn(List.of());
        when(dealerCarQueryPort.findByUserId("u-1")).thenReturn(List.of());
        when(logPort.findSentAt(any(), any(), any())).thenReturn(Optional.empty());
        when(templates.storefrontNudge(anyString(), anyString())).thenReturn(MSG);
        when(templates.founderNudge(anyString(), anyString())).thenReturn(MSG);
    }

    @Test
    void firstNudgeADayAfterVerification() {
        when(userQueryPort.findAll()).thenReturn(List.of(dealer(Duration.ofHours(30))));

        service(false).sendStorefrontNudges();

        verify(sender).send(any(), eq(LifecycleEmail.Type.STOREFRONT_NUDGE), eq("1"), eq(MSG));
    }

    @Test
    void notBeforeADayHasPassed() {
        when(userQueryPort.findAll()).thenReturn(List.of(dealer(Duration.ofHours(5))));

        service(false).sendStorefrontNudges();

        verify(sender, never()).send(any(), any(), any(), any());
    }

    @Test
    void noNudgeOnceTheGarageHasAnything() {
        when(userQueryPort.findAll()).thenReturn(List.of(dealer(Duration.ofDays(2))));
        when(importUseCase.getImportStatus("u-1")).thenReturn(
                DealerImportStatusView.builder().status(DealerImportPhase.IMPORTING).build());

        service(false).sendStorefrontNudges();

        verify(sender, never()).send(any(), any(), any(), any());
    }

    @Test
    void secondNudgeOnlyWhenEnabledAndThreeDaysAfterTheFirst() {
        when(userQueryPort.findAll()).thenReturn(List.of(dealer(Duration.ofDays(5))));
        when(logPort.findSentAt("u-1", LifecycleEmail.Type.STOREFRONT_NUDGE, "1"))
                .thenReturn(Optional.of(Instant.now().minus(Duration.ofDays(4))));

        service(false).sendStorefrontNudges();
        verify(sender, never()).send(any(), any(), any(), any());

        service(true).sendStorefrontNudges();
        verify(sender).send(any(), eq(LifecycleEmail.Type.STOREFRONT_NUDGE), eq("2"), eq(MSG));
    }

    @Test
    void candidatesExcludeCarriersOptOutsOldAndPreV40Accounts() {
        Instant now = Instant.now();
        assertTrue(StorefrontNudgeService.isCandidate(dealer(Duration.ofDays(2)), now));
        assertFalse(StorefrontNudgeService.isCandidate(dealer(Duration.ofDays(2)).asCarrier("T", "S", null), now));
        assertFalse(StorefrontNudgeService.isCandidate(dealer(Duration.ofDays(2)).withServiceNotifications(false), now));
        assertFalse(StorefrontNudgeService.isCandidate(dealer(Duration.ofDays(20)), now));
        assertFalse(StorefrontNudgeService.isCandidate(dealer(Duration.ofDays(2)).toBuilder().emailVerifiedAt(null).build(), now));
        assertFalse(StorefrontNudgeService.isCandidate(
                dealer(Duration.ofDays(2)).toBuilder().storefrontUrl("https://x.mobile.bg").build(), now));
    }
}
