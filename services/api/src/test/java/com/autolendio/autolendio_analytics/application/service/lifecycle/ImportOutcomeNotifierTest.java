package com.autolendio.autolendio_analytics.application.service.lifecycle;

import com.autolendio.autolendio_analytics.application.dto.comparables.MarketAging;
import com.autolendio.autolendio_analytics.application.dto.comparables.MarketPriceBand;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportedOfferView;
import com.autolendio.autolendio_analytics.application.dto.dealer.GarageBenchmarkView;
import com.autolendio.autolendio_analytics.application.dto.dealer.GarageBenchmarkView.Verdict;
import com.autolendio.autolendio_analytics.application.email.EmailTemplates;
import com.autolendio.autolendio_analytics.application.email.GarageEmailTemplates;
import com.autolendio.autolendio_analytics.application.email.GarageEmailTemplates.CarHighlight;
import com.autolendio.autolendio_analytics.application.email.GarageEmailTemplates.ImportDone;
import com.autolendio.autolendio_analytics.application.email.TrackedEmailSender;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.car.DealerImportFinished;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.model.system.LifecycleEmail;
import com.autolendio.autolendio_analytics.domain.port.in.car.DealerOfferImportUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.car.GarageBenchmarkUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.EmailNotificationPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.LifecycleEmailLogPort;
import com.autolendio.autolendio_analytics.infrastructure.mail.NotificationProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ImportOutcomeNotifierTest {

    private static final String HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    private final UserQueryPort userQueryPort = mock(UserQueryPort.class);
    private final GarageBenchmarkUseCase benchmarkUseCase = mock(GarageBenchmarkUseCase.class);
    private final DealerOfferImportUseCase importUseCase = mock(DealerOfferImportUseCase.class);
    private final LifecycleEmailLogPort logPort = mock(LifecycleEmailLogPort.class);
    private final TrackedEmailSender sender = mock(TrackedEmailSender.class);
    private final GarageEmailTemplates garageTemplates = mock(GarageEmailTemplates.class);
    private final EmailTemplates emailTemplates = mock(EmailTemplates.class);
    private final EmailNotificationPort emailPort = mock(EmailNotificationPort.class);

    private final ImportOutcomeNotifier notifier = new ImportOutcomeNotifier(userQueryPort, benchmarkUseCase,
            importUseCase, logPort, sender, garageTemplates, emailTemplates, emailPort,
            new NotificationProperties(List.of("team@example.com")));

    private static final EmailMessage ANY_MESSAGE = new EmailMessage("x", "s", "<p/>");

    @BeforeEach
    void setUp() {
        User dealer = User.builder().id(new User.UserId("u-1")).email(new User.Email("d@example.com"))
                .passwordHash(new User.PasswordHash(HASH)).build();
        when(userQueryPort.findById("u-1")).thenReturn(Optional.of(dealer));
        when(garageTemplates.importDone(anyString(), any())).thenReturn(ANY_MESSAGE);
        when(garageTemplates.importFailed(anyString(), anyString())).thenReturn(ANY_MESSAGE);
        when(emailTemplates.importAlert(anyString(), any(), anyString(), anyBoolean(), anyInt(), any()))
                .thenReturn(ANY_MESSAGE);
    }

    private static DealerImportedOfferView offer(long id, String make, String model) {
        return new DealerImportedOfferView(id, id, "p" + id, make, model, make + " " + model, "G", 2019, 142_000,
                150, "diesel", "auto", false, BigDecimal.valueOf(27_900), true, null, null, null, null, null, null);
    }

    private static GarageBenchmarkView car(long id, Verdict verdict, MarketAging.Verdict aging, Integer delta,
                                           MarketPriceBand.Source source) {
        return GarageBenchmarkView.builder()
                .source(GarageBenchmarkView.Source.IMPORTED)
                .itemId(id)
                .verdict(verdict)
                .askingPrice(BigDecimal.valueOf(27_900))
                .marketBand(new MarketPriceBand(BigDecimal.valueOf(24_000), BigDecimal.valueOf(25_400),
                        BigDecimal.valueOf(27_000), source))
                .priceDeltaPct(delta)
                .aging(new MarketAging(118, 93, 46, 80, 104, 30, aging))
                .build();
    }

    @Test
    void firstSuccessfulImportEmailsTheDealerAndTheTeam() {
        when(benchmarkUseCase.benchmarkGarage("u-1")).thenReturn(List.of(
                car(1, Verdict.AT_MARKET, MarketAging.Verdict.NORMAL, 1, MarketPriceBand.Source.SOLD),
                car(2, Verdict.OVERPRICED, MarketAging.Verdict.STUCK, 10, MarketPriceBand.Source.SOLD),
                car(3, Verdict.ABOVE_MARKET, MarketAging.Verdict.SLOW, 5, MarketPriceBand.Source.SOLD)));
        when(importUseCase.getImportedOffers("u-1")).thenReturn(List.of(
                offer(1, "VW", "Golf"), offer(2, "BMW", "320d"), offer(3, "Audi", "A4")));

        notifier.onImportFinished(new DealerImportFinished("u-1", "https://x.mobile.bg", true, 3, 1, false, null));

        ArgumentCaptor<ImportDone> data = ArgumentCaptor.forClass(ImportDone.class);
        verify(garageTemplates).importDone(eq("d@example.com"), data.capture());
        assertEquals(3, data.getValue().cars());
        assertEquals(2, data.getValue().atMarket());
        assertEquals(1, data.getValue().overpriced());
        assertEquals(2, data.getValue().longStayers());
        assertEquals(1, data.getValue().needAttention());
        assertEquals("imported:2", data.getValue().highlight().garageKey());
        verify(sender).send(any(), eq(LifecycleEmail.Type.IMPORT_DONE), eq("first"), eq(ANY_MESSAGE));
        verify(emailPort).send(ANY_MESSAGE);
    }

    @Test
    void laterImportsSendNothing() {
        when(logPort.existsForUser("u-1", LifecycleEmail.Type.IMPORT_DONE)).thenReturn(true);

        notifier.onImportFinished(new DealerImportFinished("u-1", "https://x.mobile.bg", true, 3, 0, false, null));

        verify(sender, never()).send(any(), any(), any(), any());
        verify(emailPort, never()).send(any());
    }

    @Test
    void failureSendsARetryEmailAtMostOncePerDayAndAlertsTheTeam() {
        notifier.onImportFinished(new DealerImportFinished("u-1", "https://x.mobile.bg", false, 0, 0, false, "boom"));

        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(sender).send(any(), eq(LifecycleEmail.Type.IMPORT_FAILED), key.capture(), eq(ANY_MESSAGE));
        assertTrue(key.getValue().matches("\\d{4}-\\d{2}-\\d{2}"), "dedupe key is the day");
        verify(emailTemplates).importAlert(eq("team@example.com"), any(), eq("https://x.mobile.bg"), eq(false), eq(0), eq("boom"));
    }

    @Test
    void highlightPrefersStuckThenOverpricedThenUnderpriced() {
        Map<Long, DealerImportedOfferView> offers = Map.of(
                1L, offer(1, "VW", "Golf"), 2L, offer(2, "BMW", "320d"), 3L, offer(3, "Skoda", "Superb"));

        CarHighlight under = ImportOutcomeNotifier.highlight(List.of(
                car(3, Verdict.UNDERPRICED, MarketAging.Verdict.NORMAL, -12, MarketPriceBand.Source.SOLD)), offers);
        CarHighlight over = ImportOutcomeNotifier.highlight(List.of(
                car(3, Verdict.UNDERPRICED, MarketAging.Verdict.NORMAL, -12, MarketPriceBand.Source.SOLD),
                car(2, Verdict.OVERPRICED, MarketAging.Verdict.NORMAL, 14, MarketPriceBand.Source.SOLD)), offers);
        CarHighlight stuck = ImportOutcomeNotifier.highlight(List.of(
                car(2, Verdict.OVERPRICED, MarketAging.Verdict.NORMAL, 14, MarketPriceBand.Source.SOLD),
                car(1, Verdict.AT_MARKET, MarketAging.Verdict.STUCK, 2, MarketPriceBand.Source.SOLD)), offers);

        assertEquals("imported:3", under.garageKey());
        assertTrue(under.verdict().startsWith("Доста под пазара"));
        assertEquals("imported:2", over.garageKey());
        assertEquals("imported:1", stuck.garageKey());
        assertTrue(stuck.verdict().startsWith("Застояла"));
        assertTrue(stuck.why().contains("9 от 10"));
    }

    @Test
    void normalHagglingRangeIsNeverFlagged() {
        assertNull(ImportOutcomeNotifier.highlight(List.of(
                car(1, Verdict.BELOW_MARKET, MarketAging.Verdict.SLOW, -7, MarketPriceBand.Source.SOLD),
                car(2, Verdict.ABOVE_MARKET, MarketAging.Verdict.NORMAL, 8, MarketPriceBand.Source.SOLD)),
                Map.of(1L, offer(1, "VW", "Golf"), 2L, offer(2, "BMW", "320d"))));
    }

    @Test
    void euroGapOnlyOnASoldBasedBand() {
        DealerImportedOfferView skoda = offer(3, "Skoda", "Superb");

        String sold = ImportOutcomeNotifier.describe(
                car(3, Verdict.UNDERPRICED, MarketAging.Verdict.NORMAL, -12, MarketPriceBand.Source.SOLD), skoda).facts();
        String listing = ImportOutcomeNotifier.describe(
                car(3, Verdict.UNDERPRICED, MarketAging.Verdict.NORMAL, -12, MarketPriceBand.Source.LISTING_ANCHORED), skoda).facts();

        assertTrue(sold.contains("под пазара"));
        assertTrue(!listing.contains("под пазара"));
    }
}
