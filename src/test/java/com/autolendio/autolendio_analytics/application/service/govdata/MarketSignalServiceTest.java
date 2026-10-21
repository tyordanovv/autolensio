package com.autolendio.autolendio_analytics.application.service.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.MarketSignalRun;
import com.autolendio.autolendio_analytics.application.dto.govdata.MarketSignalsView;
import com.autolendio.autolendio_analytics.application.dto.govdata.MarketTrendsView;
import com.autolendio.autolendio_analytics.application.dto.govdata.ModelSignalView;
import com.autolendio.autolendio_analytics.application.dto.govdata.MonthlyCount;
import com.autolendio.autolendio_analytics.domain.model.govdata.VehicleCondition;
import com.autolendio.autolendio_analytics.domain.model.govdata.MarketSignal;
import com.autolendio.autolendio_analytics.domain.model.govdata.SignalConfidence;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.GovRegistrationQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.MarketListingQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.MarketSignalPort;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MarketSignalServiceTest {

    private final GovRegistrationQueryPort registrations = mock(GovRegistrationQueryPort.class);
    private final MarketListingQueryPort listings = mock(MarketListingQueryPort.class);
    private final MarketSignalPort store = mock(MarketSignalPort.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-10-21T08:00:00Z"), ZoneOffset.UTC);
    private final MarketSignalService service =
            new MarketSignalService(registrations, listings, store, MarketSignalPolicy.defaults(), 0.85, clock);

    @Test
    void windowNeverReachesIntoTheAsOfMonth() {
        // Latest ingested month is newer than the snapshot: the run must not look ahead of its listings.
        MarketSignalService.Window w = MarketSignalService.window(LocalDate.of(2026, 7, 7), LocalDate.of(2026, 9, 1));

        assertEquals(LocalDate.of(2026, 6, 1), w.to());
        assertEquals(LocalDate.of(2025, 7, 1), w.from());
    }

    @Test
    void windowEndsAtTheLatestIngestedMonthWhenThatIsOlder() {
        MarketSignalService.Window w = MarketSignalService.window(LocalDate.of(2026, 10, 21), LocalDate.of(2026, 8, 1));

        assertEquals(LocalDate.of(2026, 8, 1), w.to());
    }

    @Test
    void persistingASecondRunForTheSameDateIsRefused() {
        when(store.existsForAsOf(LocalDate.of(2026, 10, 21))).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> service.compute(LocalDate.of(2026, 10, 21), true, "ADMIN"));
    }

    @Test
    void notDueWhenThisMonthAlreadyHasARunOnTheLatestImports() {
        when(registrations.findLatestMonth()).thenReturn(Optional.of(LocalDate.of(2026, 9, 1)));
        when(store.findRecent(1)).thenReturn(List.of(run(LocalDate.of(2026, 10, 3), LocalDate.of(2026, 9, 1), List.of())));

        assertTrue(service.computeIfDue().isEmpty());
        verify(listings, never()).listingObservations(any());
    }

    @Test
    void aFreshDeployWithOnlyTheNewestMonthComputesNothing() {
        when(registrations.findLatestMonth()).thenReturn(Optional.of(LocalDate.of(2026, 9, 1)));
        when(store.findRecent(1)).thenReturn(List.of());
        when(registrations.nationalMonthly(any())).thenReturn(List.of(
                new MonthlyCount(LocalDate.of(2026, 9, 1), VehicleCondition.USED, 19_000)));

        assertTrue(service.computeIfDue().isEmpty());
        assertThrows(IllegalStateException.class, () -> service.compute(LocalDate.of(2026, 10, 21), false, "ADMIN"));
        verify(store, never()).save(any());
    }

    @Test
    void nothingIsDueWithoutGovernmentData() {
        when(registrations.findLatestMonth()).thenReturn(Optional.empty());

        assertTrue(service.computeIfDue().isEmpty());
    }

    @Test
    void screenGroupsSignalsHighConfidenceFirst() {
        ModelSignalView weak = signal("Weak", MarketSignal.STOCK, SignalConfidence.MEDIUM, 50.0);
        ModelSignalView strong = signal("Strong", MarketSignal.STOCK, SignalConfidence.HIGH, 35.0);
        ModelSignalView avoid = signal("Civic", MarketSignal.AVOID, SignalConfidence.HIGH, 26.0);
        ModelSignalView none = signal("Golf", null, null, 31.0);
        when(store.findLatest()).thenReturn(Optional.of(run(LocalDate.of(2026, 10, 3), LocalDate.of(2026, 9, 1),
                List.of(weak, none, avoid, strong))));

        MarketSignalsView view = service.signals();

        assertEquals(List.of("Strong", "Weak"), view.stock().stream().map(ModelSignalView::model).toList());
        assertEquals(List.of("Civic"), view.avoid().stream().map(ModelSignalView::model).toList());
        assertTrue(view.niche().isEmpty());
    }

    private static MarketSignalRun run(LocalDate asOf, LocalDate importsTo, List<ModelSignalView> models) {
        return new MarketSignalRun(1L, asOf, importsTo.minusMonths(11), importsTo, 30.0, 100, 220_000, -1.0, 90,
                "SCHEDULED", MarketTrendsView.empty(), Instant.now(), models);
    }

    private static ModelSignalView signal(String model, MarketSignal signal, SignalConfidence confidence, Double p30) {
        return new ModelSignalView("make", model, 1000, 1000, null, null, 300, 300, 50.0, p30, 1.0, 90, 40.0, 3.0,
                null, signal, confidence, null, null, null, LocalDate.of(2025, 12, 1));
    }
}
