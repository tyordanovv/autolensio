package com.autolendio.autolendio_analytics.application.service.consumer;

import com.autolendio.autolendio_analytics.application.comparables.ComparableSliceResolver;
import com.autolendio.autolendio_analytics.application.comparables.MarketPriceBandResolver;
import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerValuationCommand;
import com.autolendio.autolendio_analytics.application.dto.model.ActiveCarRaw;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import com.autolendio.autolendio_analytics.application.dto.model.SoldCarRaw;
import com.autolendio.autolendio_analytics.application.email.ConsumerReportEmailTemplates;
import com.autolendio.autolendio_analytics.application.email.EmailContext;
import com.autolendio.autolendio_analytics.application.service.analytics.ConfigStatsFactory;
import com.autolendio.autolendio_analytics.application.service.analytics.SoldCarAnalyticsCalculator;
import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;
import com.autolendio.autolendio_analytics.domain.model.consumer.ConsumerLead;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.CarOfferModelAnalyticsQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.consumer.ConsumerLeadCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.consumer.ConsumerLeadQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.EmailNotificationPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;



@ExtendWith(MockitoExtension.class)
class ConsumerValuationServiceTest {

    @Mock private ConsumerLeadQueryPort leadQueryPort;
    @Mock private ConsumerLeadCommandPort leadCommandPort;
    @Mock private CarOfferModelAnalyticsQueryPort analyticsQueryPort;
    @Mock private CarGenerationQueryPort generationQueryPort;
    @Mock private EmailNotificationPort emailPort;

    private ConsumerValuationService service;

    private final ConsumerValuationCommand command = new ConsumerValuationCommand(
            "client@example.com", "+359881234567",
            "BMW", "3 Series", "F30", "diesel", false, 2016, 180_000, null);

    @BeforeEach
    void setUp() {
        service = new ConsumerValuationService(
                leadQueryPort,
                leadCommandPort,
                new ComparableSliceResolver(
                        analyticsQueryPort,
                        generationQueryPort,
                        new SoldCarAnalyticsCalculator(new ConfigStatsFactory(5, 15, 5, 15, 12, 90)),
                        250_000,
                        300_000),
                new MarketPriceBandResolver(8, 8.0),
                new ConsumerReportEmailTemplates(new EmailContext("", "https://dashboard.autolensio.com", "https://autolensio.com", "https://api.autolensio.com", "", "", "")),
                emailPort);
    }

    @Test
    void firstRequestSavesLeadWithCountOneAndSendsReport() {
        stubEmptyOffers();

        service.requestSellValuation(command);

        ArgumentCaptor<ConsumerLead> leadCaptor = ArgumentCaptor.forClass(ConsumerLead.class);
        verify(leadCommandPort).save(leadCaptor.capture());
        ConsumerLead lead = leadCaptor.getValue();
        assertEquals("client@example.com", lead.getEmail());
        assertEquals(ConsumerLead.Intent.SELL, lead.getIntent());
        assertEquals(1, lead.getRequestCount());
        assertEquals("BMW", lead.getMake());

        ArgumentCaptor<EmailMessage> emailCaptor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailPort).send(emailCaptor.capture());
        assertEquals("client@example.com", emailCaptor.getValue().to());
    }

    @Test
    void buyRequestSavesBuyLeadAndSendsBuyReport() {
        stubEmptyOffers();

        service.requestBuyValuation(command);

        verify(leadQueryPort).find("client@example.com", ConsumerLead.Intent.BUY);

        ArgumentCaptor<ConsumerLead> leadCaptor = ArgumentCaptor.forClass(ConsumerLead.class);
        verify(leadCommandPort).save(leadCaptor.capture());
        assertEquals(ConsumerLead.Intent.BUY, leadCaptor.getValue().getIntent());

        ArgumentCaptor<EmailMessage> emailCaptor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailPort).send(emailCaptor.capture());
        assertTrue(emailCaptor.getValue().subject().startsWith("BMW 3 Series"));
        assertTrue(emailCaptor.getValue().htmlBody().contains("/kupuvam?utm_source=email"));
    }

    @Test
    void buyCooldownIsIndependentOfSellLead() {
        // A fresh SELL request exists, but the BUY intent has no lead yet — email must go out
        when(leadQueryPort.find("client@example.com", ConsumerLead.Intent.BUY)).thenReturn(Optional.empty());
        when(analyticsQueryPort.findSoldOffers(any())).thenReturn(List.of());
        when(analyticsQueryPort.findActiveOffers(any())).thenReturn(List.of());

        service.requestBuyValuation(command);

        verify(emailPort).send(any(EmailMessage.class));
    }

    @Test
    void repeatWithinCooldownUpdatesLeadButSkipsEmail() {
        when(leadQueryPort.find("client@example.com", ConsumerLead.Intent.SELL))
                .thenReturn(Optional.of(existingLead(Instant.now().minus(5, ChronoUnit.MINUTES), 2)));

        service.requestSellValuation(command);

        ArgumentCaptor<ConsumerLead> leadCaptor = ArgumentCaptor.forClass(ConsumerLead.class);
        verify(leadCommandPort).save(leadCaptor.capture());
        assertEquals(3, leadCaptor.getValue().getRequestCount());

        verifyNoInteractions(analyticsQueryPort, emailPort);
    }

    @Test
    void repeatAfterCooldownSendsReportAgain() {
        when(leadQueryPort.find("client@example.com", ConsumerLead.Intent.SELL))
                .thenReturn(Optional.of(existingLead(Instant.now().minus(2, ChronoUnit.HOURS), 1)));
        when(analyticsQueryPort.findSoldOffers(any())).thenReturn(List.of());
        when(analyticsQueryPort.findActiveOffers(any())).thenReturn(List.of());

        service.requestSellValuation(command);

        verify(emailPort).send(any(EmailMessage.class));
    }

    @Test
    void repeatWithoutPhoneKeepsPreviouslyCapturedPhone() {
        when(leadQueryPort.find("client@example.com", ConsumerLead.Intent.SELL))
                .thenReturn(Optional.of(existingLead(Instant.now().minus(2, ChronoUnit.HOURS), 1)));
        when(analyticsQueryPort.findSoldOffers(any())).thenReturn(List.of());
        when(analyticsQueryPort.findActiveOffers(any())).thenReturn(List.of());

        ConsumerValuationCommand withoutPhone = new ConsumerValuationCommand(
                "client@example.com", null,
                "BMW", "3 Series", "F30", "diesel", false, 2016, 180_000, null);
        service.requestSellValuation(withoutPhone);

        ArgumentCaptor<ConsumerLead> leadCaptor = ArgumentCaptor.forClass(ConsumerLead.class);
        verify(leadCommandPort).save(leadCaptor.capture());
        assertEquals("+359000000000", leadCaptor.getValue().getPhone());
    }

    // ── ladder / filter construction ─────────────────────────────────

    @Test
    void queriesSpecSliceWithYearAndKmWindowsAndWholeGenerationContext() {
        stubEmptyOffers();

        service.requestSellValuation(command);

        // generation context first, then spec, then the year-widened rung
        List<CarOfferFilterQuery> filters = capturedSoldFilters(3);

        CarOfferFilterQuery generation = filters.get(0);
        assertEquals("BMW", generation.getMake());
        assertNull(generation.getMinYear());
        assertNull(generation.getEngine());

        CarOfferFilterQuery spec = filters.get(1);
        assertEquals(2015, spec.getMinYear());
        assertEquals(2017, spec.getMaxYear());
        assertEquals(155_000, spec.getMinKm());
        assertEquals(205_000, spec.getMaxKm());
        assertEquals("diesel", spec.getEngine());
        assertEquals(false, spec.getAllWheelDrive());
    }

    @Test
    void kmWindowIsClampedAtZeroForLowMileageCars() {
        stubEmptyOffers();

        ConsumerValuationCommand lowKm = new ConsumerValuationCommand(
                "client@example.com", null,
                "BMW", "3 Series", "F30", "diesel", false, 2023, 10_000, null);
        service.requestSellValuation(lowKm);

        assertEquals(0, capturedSoldFilters(3).get(1).getMinKm());
    }

    @Test
    void highMileageUsesOpenEndedTopBucket() {
        stubEmptyOffers();

        ConsumerValuationCommand highKm = new ConsumerValuationCommand(
                "client@example.com", null,
                "Audi", "A8", "D4", "diesel", true, 2015, 320_000, null);
        service.requestSellValuation(highKm);

        CarOfferFilterQuery spec = capturedSoldFilters(3).get(1);
        assertEquals(300_000, spec.getMinKm());
        assertNull(spec.getMaxKm());
    }

    @Test
    void upperMidMileageUsesFixedHighKmBucket() {
        stubEmptyOffers();

        ConsumerValuationCommand midHighKm = new ConsumerValuationCommand(
                "client@example.com", null,
                "BMW", "3 Series", "F30", "diesel", false, 2016, 260_000, null);
        service.requestSellValuation(midHighKm);

        CarOfferFilterQuery spec = capturedSoldFilters(3).get(1);
        assertEquals(250_000, spec.getMinKm());
        assertEquals(300_000, spec.getMaxKm());
    }

    @Test
    void yearWidenedRungIsClampedToGenerationBounds() {
        stubEmptyOffers();
        when(generationQueryPort.findGeneration("BMW", "3 Series", "F30"))
                .thenReturn(Optional.of(CarGeneration.create("BMW", "3 Series", "F30", 2012, 2016, null)));

        service.requestSellValuation(command);   // year 2016 -> ±2 = 2014..2018, clamped to ..2016

        CarOfferFilterQuery widened = capturedSoldFilters(3).get(2);
        assertEquals(2014, widened.getMinYear());
        assertEquals(2016, widened.getMaxYear());
        // km window must not widen with the years — km outweighs year inside a generation
        assertEquals(155_000, widened.getMinKm());
        assertEquals(205_000, widened.getMaxKm());
    }

    @Test
    void skipsYearWidenedRungWhenBoundsClampItOntoTheSpecWindow() {
        stubEmptyOffers();
        when(generationQueryPort.findGeneration("BMW", "3 Series", "F30"))
                .thenReturn(Optional.of(CarGeneration.create("BMW", "3 Series", "F30", 2015, 2017, null)));

        service.requestSellValuation(command);   // widened 2015..2017 == spec window -> duplicate rung skipped

        List<CarOfferFilterQuery> filters = capturedSoldFilters(2);
        assertNull(filters.get(0).getMinYear());          // generation context
        assertEquals(2015, filters.get(1).getMinYear());  // spec
    }

    @Test
    void psBandIsRelativeWithFloorAroundEnteredPower() {
        stubEmptyOffers();

        service.requestSellValuation(withPs(600));

        CarOfferFilterQuery psBand = capturePsSpecFilter();
        assertEquals(540, psBand.getMinPs());   // 600 - max(15, 10%=60) = 540
        assertEquals(660, psBand.getMaxPs());
    }

    @Test
    void psBandUsesAbsoluteFloorForLowPower() {
        stubEmptyOffers();

        service.requestSellValuation(withPs(150));

        CarOfferFilterQuery psBand = capturePsSpecFilter();
        assertEquals(135, psBand.getMinPs());   // 150 - max(15, 10%=15) = 135
        assertEquals(165, psBand.getMaxPs());
    }

    @Test
    void psBandMinIsClampedAtZero() {
        stubEmptyOffers();

        service.requestSellValuation(withPs(10));

        CarOfferFilterQuery psBand = capturePsSpecFilter();
        assertEquals(0, psBand.getMinPs());      // 10 - 15 clamped to 0
        assertEquals(25, psBand.getMaxPs());
    }

    @Test
    void noPsSkipsThePowerSliceEntirely() {
        stubEmptyOffers();

        service.requestSellValuation(command);   // command has null ps

        // generation, spec and year-widened slices only — no PS-band slice
        assertTrue(capturedSoldFilters(3).stream().allMatch(f -> f.getMinPs() == null));
    }

    @Test
    void usesPsBandSliceWhenItHasEnoughSalesAndDoesNotRelax() {
        when(leadQueryPort.find(anyString(), any())).thenReturn(Optional.empty());
        when(analyticsQueryPort.findSoldOffers(any())).thenReturn(List.of());
        // the PS-matched slice has plenty of priced sales; the broader slices are empty
        when(analyticsQueryPort.findSoldOffers(argThat(f -> f != null && f.getMinPs() != null)))
                .thenReturn(soldRows(6));
        when(analyticsQueryPort.findActiveOffers(any())).thenReturn(List.of());

        service.requestSellValuation(withPs(150));

        String body = captureEmail().htmlBody();
        assertFalse(body.contains("Включихме всички мощности"));   // no relaxation
        assertTrue(body.contains("150\u00A0к.с."));                 // power echoed in summary
    }

    @Test
    void relaxesPsBandAndInformsUserWhenTooFewMatchThatPower() {
        when(leadQueryPort.find(anyString(), any())).thenReturn(Optional.empty());
        when(analyticsQueryPort.findSoldOffers(any())).thenReturn(List.of());
        // only 2 sales at this power -> price confidence RED -> rung rejected -> relax;
        // the PS-free spec slice has enough sales to stand on its own
        when(analyticsQueryPort.findSoldOffers(
                argThat(f -> f != null && f.getMinPs() == null && f.getMinYear() != null)))
                .thenReturn(soldRows(6));
        when(analyticsQueryPort.findSoldOffers(argThat(f -> f != null && f.getMinPs() != null)))
                .thenReturn(soldRows(2));
        when(analyticsQueryPort.findActiveOffers(any())).thenReturn(List.of());

        service.requestSellValuation(withPs(150));

        assertTrue(captureEmail().htmlBody().contains("Включихме всички мощности"));
    }

    @Test
    void anchorsBandOnDiscountedAskingPricesWhenSoldMedianExceedsAskingMedian() {
        when(leadQueryPort.find(anyString(), any())).thenReturn(Optional.empty());
        when(analyticsQueryPort.findSoldOffers(any())).thenReturn(List.of());
        when(analyticsQueryPort.findActiveOffers(any())).thenReturn(List.of());
        // relist-contaminated spec slice: 6 "sales" at 25k against 6 live listings at 20k
        when(analyticsQueryPort.findSoldOffers(argThat(f -> f != null && f.getMinYear() != null)))
                .thenReturn(soldRows(6, "25000"));
        when(analyticsQueryPort.findActiveOffers(argThat(f -> f != null && f.getMinYear() != null)))
                .thenReturn(activeRows(6, "20000"));

        service.requestSellValuation(command);

        String body = captureEmail().htmlBody();
        // 20 000 × 0.92 (default 8% negotiation discount) — the fake 25k sales must not headline
        assertTrue(body.contains("18\u00A0400\u00A0€"));
        assertFalse(body.contains("25\u00A0000\u00A0€"));
        assertTrue(body.contains("тръгнахме от обявите в момента"));
        assertTrue(body.contains("ориентировъчно"));
    }

    @Test
    void persistsEnteredPowerOnLead() {
        stubEmptyOffers();

        service.requestSellValuation(withPs(150));

        ArgumentCaptor<ConsumerLead> leadCaptor = ArgumentCaptor.forClass(ConsumerLead.class);
        verify(leadCommandPort).save(leadCaptor.capture());
        assertEquals(150, leadCaptor.getValue().getPs());
    }

    private void stubEmptyOffers() {
        when(leadQueryPort.find(anyString(), any())).thenReturn(Optional.empty());
        when(analyticsQueryPort.findSoldOffers(any())).thenReturn(List.of());
        when(analyticsQueryPort.findActiveOffers(any())).thenReturn(List.of());
    }

    private List<CarOfferFilterQuery> capturedSoldFilters(int expectedCount) {
        ArgumentCaptor<CarOfferFilterQuery> captor = ArgumentCaptor.forClass(CarOfferFilterQuery.class);
        verify(analyticsQueryPort, times(expectedCount)).findSoldOffers(captor.capture());
        return captor.getAllValues();
    }

    private CarOfferFilterQuery capturePsSpecFilter() {
        ArgumentCaptor<CarOfferFilterQuery> captor = ArgumentCaptor.forClass(CarOfferFilterQuery.class);
        verify(analyticsQueryPort, atLeastOnce()).findSoldOffers(captor.capture());
        return captor.getAllValues().stream()
                .filter(f -> f.getMinPs() != null)
                .findFirst()
                .orElseThrow(() -> new AssertionError("no PS-band filter was issued"));
    }

    private EmailMessage captureEmail() {
        ArgumentCaptor<EmailMessage> captor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailPort).send(captor.capture());
        return captor.getValue();
    }

    private static ConsumerValuationCommand withPs(int ps) {
        return new ConsumerValuationCommand(
                "client@example.com", "+359881234567",
                "BMW", "3 Series", "F30", "diesel", false, 2016, 180_000, ps);
    }

    private static List<SoldCarRaw> soldRows(int count) {
        return soldRows(count, "12000");
    }

    private static List<SoldCarRaw> soldRows(int count, String price) {
        SoldCarRaw row = new SoldCarRaw("diesel", "automatic", 180_000,
                new BigDecimal(price), LocalDate.now().minusDays(30), LocalDate.now().minusDays(10));
        return Collections.nCopies(count, row);
    }

    private static List<ActiveCarRaw> activeRows(int count, String price) {
        return Collections.nCopies(count,
                new ActiveCarRaw("diesel", "automatic", 180_000, new BigDecimal(price), 30));
    }

    private static ConsumerLead existingLead(Instant lastRequestedAt, int requestCount) {
        return ConsumerLead.builder()
                .email("client@example.com")
                .intent(ConsumerLead.Intent.SELL)
                .phone("+359000000000")
                .make("BMW")
                .model("3 Series")
                .generation("F30")
                .year(2016)
                .requestCount(requestCount)
                .createdAt(lastRequestedAt.minus(30, ChronoUnit.DAYS))
                .lastRequestedAt(lastRequestedAt)
                .build();
    }
}
