package com.autolendio.autolendio_analytics.application.service.consumer;

import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerValuationCommand;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import com.autolendio.autolendio_analytics.application.dto.model.SoldCarRaw;
import com.autolendio.autolendio_analytics.application.email.ConsumerReportEmailTemplates;
import com.autolendio.autolendio_analytics.application.service.analytics.ConfigStatsFactory;
import com.autolendio.autolendio_analytics.application.service.analytics.SoldCarAnalyticsCalculator;
import com.autolendio.autolendio_analytics.domain.model.ConsumerLead;
import com.autolendio.autolendio_analytics.domain.model.EmailMessage;
import com.autolendio.autolendio_analytics.domain.port.out.CarOfferModelAnalyticsQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.ConsumerLeadCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.ConsumerLeadQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.EmailNotificationPort;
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
                analyticsQueryPort,
                new SoldCarAnalyticsCalculator(new ConfigStatsFactory(5, 15, 5, 15)),
                new ConsumerReportEmailTemplates("", "https://autolensio.com"),
                emailPort);
    }

    @Test
    void firstRequestSavesLeadWithCountOneAndSendsReport() {
        when(leadQueryPort.find(anyString(), any())).thenReturn(Optional.empty());
        when(analyticsQueryPort.findSoldOffers(any())).thenReturn(List.of());
        when(analyticsQueryPort.findActiveOffers(any())).thenReturn(List.of());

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
        when(leadQueryPort.find(anyString(), any())).thenReturn(Optional.empty());
        when(analyticsQueryPort.findSoldOffers(any())).thenReturn(List.of());
        when(analyticsQueryPort.findActiveOffers(any())).thenReturn(List.of());

        service.requestBuyValuation(command);

        verify(leadQueryPort).find("client@example.com", ConsumerLead.Intent.BUY);

        ArgumentCaptor<ConsumerLead> leadCaptor = ArgumentCaptor.forClass(ConsumerLead.class);
        verify(leadCommandPort).save(leadCaptor.capture());
        assertEquals(ConsumerLead.Intent.BUY, leadCaptor.getValue().getIntent());

        ArgumentCaptor<EmailMessage> emailCaptor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailPort).send(emailCaptor.capture());
        assertEquals("Реалната цена на BMW 3 Series", emailCaptor.getValue().subject());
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

    @Test
    void queriesSpecSliceWithYearAndKmWindowsAndWholeGenerationContext() {
        when(leadQueryPort.find(anyString(), any())).thenReturn(Optional.empty());
        when(analyticsQueryPort.findSoldOffers(any())).thenReturn(List.of());
        when(analyticsQueryPort.findActiveOffers(any())).thenReturn(List.of());

        service.requestSellValuation(command);

        ArgumentCaptor<CarOfferFilterQuery> filterCaptor = ArgumentCaptor.forClass(CarOfferFilterQuery.class);
        verify(analyticsQueryPort, times(2)).findSoldOffers(filterCaptor.capture());

        CarOfferFilterQuery spec = filterCaptor.getAllValues().get(0);
        assertEquals(2015, spec.getMinYear());
        assertEquals(2017, spec.getMaxYear());
        assertEquals(155_000, spec.getMinKm());
        assertEquals(205_000, spec.getMaxKm());
        assertEquals("diesel", spec.getEngine());
        assertEquals(false, spec.getAllWheelDrive());

        CarOfferFilterQuery generation = filterCaptor.getAllValues().get(1);
        assertEquals("BMW", generation.getMake());
        assertNull(generation.getMinYear());
        assertNull(generation.getEngine());
    }

    @Test
    void kmWindowIsClampedAtZeroForLowMileageCars() {
        when(leadQueryPort.find(anyString(), any())).thenReturn(Optional.empty());
        when(analyticsQueryPort.findSoldOffers(any())).thenReturn(List.of());
        when(analyticsQueryPort.findActiveOffers(any())).thenReturn(List.of());

        ConsumerValuationCommand lowKm = new ConsumerValuationCommand(
                "client@example.com", null,
                "BMW", "3 Series", "F30", "diesel", false, 2023, 10_000, null);
        service.requestSellValuation(lowKm);

        ArgumentCaptor<CarOfferFilterQuery> filterCaptor = ArgumentCaptor.forClass(CarOfferFilterQuery.class);
        verify(analyticsQueryPort, times(2)).findSoldOffers(filterCaptor.capture());
        assertEquals(0, filterCaptor.getAllValues().get(0).getMinKm());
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

        // only the spec and whole-generation slices are queried — no PS-band slice
        ArgumentCaptor<CarOfferFilterQuery> captor = ArgumentCaptor.forClass(CarOfferFilterQuery.class);
        verify(analyticsQueryPort, times(2)).findSoldOffers(captor.capture());
        assertTrue(captor.getAllValues().stream().allMatch(f -> f.getMinPs() == null));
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
        assertFalse(body.contains("всички мощностни варианти"));   // no relaxation
        assertTrue(body.contains("150 к.с."));                     // power echoed in summary
    }

    @Test
    void relaxesPsBandAndInformsUserWhenTooFewMatchThatPower() {
        when(leadQueryPort.find(anyString(), any())).thenReturn(Optional.empty());
        when(analyticsQueryPort.findSoldOffers(any())).thenReturn(List.of());
        // only 2 sales at this power -> price confidence RED -> not reliable -> relax
        when(analyticsQueryPort.findSoldOffers(argThat(f -> f != null && f.getMinPs() != null)))
                .thenReturn(soldRows(2));
        when(analyticsQueryPort.findActiveOffers(any())).thenReturn(List.of());

        service.requestSellValuation(withPs(150));

        assertTrue(captureEmail().htmlBody().contains("всички мощностни варианти"));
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
        SoldCarRaw row = new SoldCarRaw("diesel", "automatic", 150_000,
                new BigDecimal("12000"), LocalDate.now().minusDays(30), LocalDate.now().minusDays(10));
        return Collections.nCopies(count, row);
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
