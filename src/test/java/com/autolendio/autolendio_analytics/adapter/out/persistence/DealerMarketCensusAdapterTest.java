package com.autolendio.autolendio_analytics.adapter.out.persistence;

import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.caroffer.DealerMarketCensusAdapter;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dealer.DealerMarketCoverageProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dealer.DealerMarketRowProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerMarketCensusView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class DealerMarketCensusAdapterTest {

    @Mock
    private CarOfferAnalyticsRepository repository;

    @InjectMocks
    private DealerMarketCensusAdapter adapter;

    private DealerMarketCoverageProjection coverage(
            Long total, Long active, Long withDealer, Long activeWithDealer, Long distinct, Long registered) {
        DealerMarketCoverageProjection projection = Mockito.mock(DealerMarketCoverageProjection.class);
        Mockito.when(projection.getTotalOffers()).thenReturn(total);
        Mockito.when(projection.getActiveOffers()).thenReturn(active);
        Mockito.when(projection.getOffersWithDealer()).thenReturn(withDealer);
        Mockito.when(projection.getActiveOffersWithDealer()).thenReturn(activeWithDealer);
        Mockito.when(projection.getDistinctDealers()).thenReturn(distinct);
        Mockito.when(projection.getRegisteredDealers()).thenReturn(registered);
        return projection;
    }

    @Test
    void derivesCoveragePercentagesAndMapsDealerRows() {
        DealerMarketCoverageProjection coverage = coverage(16L, 11L, 12L, 8L, 2L, 1L);
        Mockito.when(repository.findDealerMarketCoverage()).thenReturn(coverage);

        DealerMarketRowProjection row = Mockito.mock(DealerMarketRowProjection.class);
        Mockito.when(row.getDealerUrl()).thenReturn("https://dealera.mobile.bg");
        Mockito.when(row.getDealerName()).thenReturn("Dealer A");
        Mockito.when(row.getDealerLocation()).thenReturn("гр. София");
        Mockito.when(row.getActiveOffers()).thenReturn(4L);
        Mockito.when(row.getSoldLast90d()).thenReturn(2L);
        Mockito.when(row.getRegistered()).thenReturn(true);
        Mockito.when(repository.findDealerMarketRows(100)).thenReturn(List.of(row));

        DealerMarketCensusView view = adapter.census(100);

        assertEquals(75, view.dealerCoveragePct());   // 12 of 16
        assertEquals(73, view.activeDealerCoveragePct()); // 8 of 11, rounded
        assertEquals(2, view.distinctDealers());
        assertEquals(1, view.registeredDealers());

        DealerMarketCensusView.DealerMarketRow mapped = view.dealers().getFirst();
        assertEquals("https://dealera.mobile.bg", mapped.dealerUrl());
        assertEquals(4, mapped.activeOffers());
        assertEquals(2, mapped.soldLast90d());
        assertTrue(mapped.registered());
    }

    @Test
    void reportsZeroRatherThanDividingByZeroOnAnEmptyMarket() {
        DealerMarketCoverageProjection coverage = coverage(0L, 0L, 0L, 0L, 0L, 0L);
        Mockito.when(repository.findDealerMarketCoverage()).thenReturn(coverage);
        Mockito.when(repository.findDealerMarketRows(100)).thenReturn(List.of());

        DealerMarketCensusView view = adapter.census(100);

        assertEquals(0, view.dealerCoveragePct());
        assertEquals(0, view.activeDealerCoveragePct());
        assertTrue(view.dealers().isEmpty());
    }

    @Test
    void treatsNullCountsAsZero() {
        DealerMarketCoverageProjection coverage = coverage(null, null, null, null, null, null);
        Mockito.when(repository.findDealerMarketCoverage()).thenReturn(coverage);

        DealerMarketRowProjection row = Mockito.mock(DealerMarketRowProjection.class);
        Mockito.when(row.getDealerUrl()).thenReturn("https://dealerb.mobile.bg");
        Mockito.when(row.getActiveOffers()).thenReturn(null);
        Mockito.when(row.getSoldLast90d()).thenReturn(null);
        Mockito.when(row.getRegistered()).thenReturn(null);
        Mockito.when(repository.findDealerMarketRows(100)).thenReturn(List.of(row));

        DealerMarketCensusView view = adapter.census(100);

        assertEquals(0, view.totalOffers());
        assertEquals(0, view.dealerCoveragePct());
        // an unclaimed storefront must not read as registered just because the flag came back null
        assertFalse(view.dealers().getFirst().registered());
        assertEquals(0, view.dealers().getFirst().activeOffers());
    }
}
