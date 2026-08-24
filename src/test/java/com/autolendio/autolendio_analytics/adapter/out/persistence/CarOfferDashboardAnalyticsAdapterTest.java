package com.autolendio.autolendio_analytics.adapter.out.persistence;

import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.caroffer.CarOfferDashboardAnalyticsAdapter;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dashboard.DashboardOverviewProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import com.autolendio.autolendio_analytics.application.dto.dashboard.DashboardOverviewRow;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@ExtendWith(MockitoExtension.class)
class CarOfferDashboardAnalyticsAdapterTest {

    @Mock
    private CarOfferAnalyticsRepository repository;

    @InjectMocks
    private CarOfferDashboardAnalyticsAdapter adapter;

    @Test
    void mapsProjectionAndRoundsInterpolatedDaysToWholeDays() {
        DashboardOverviewProjection projection = Mockito.mock(DashboardOverviewProjection.class);
        Mockito.when(projection.getMake()).thenReturn("BMW");
        Mockito.when(projection.getModel()).thenReturn("320d");
        Mockito.when(projection.getComputedGeneration()).thenReturn("G01");
        Mockito.when(projection.getActiveCount()).thenReturn(12L);
        Mockito.when(projection.getSoldCount()).thenReturn(20L);
        Mockito.when(projection.getDtsMedian()).thenReturn(19.5);
        Mockito.when(projection.getDtsP25()).thenReturn(10.25);
        Mockito.when(projection.getDtsP75()).thenReturn(33.75);
        Mockito.when(projection.getPriceP25()).thenReturn(new BigDecimal("18000"));
        Mockito.when(projection.getPriceMedian()).thenReturn(new BigDecimal("20000"));
        Mockito.when(projection.getPriceP75()).thenReturn(new BigDecimal("22000"));
        Mockito.when(projection.getAskingMedian()).thenReturn(new BigDecimal("21000"));

        Mockito.when(repository.findDashboardOverview(Mockito.anyInt())).thenReturn(List.of(projection));

        List<DashboardOverviewRow> result = adapter.getDashboardOverview();

        assertEquals(1, result.size());
        DashboardOverviewRow row = result.getFirst();
        assertEquals("BMW", row.make());
        assertEquals("320d", row.model());
        assertEquals("G01", row.computedGeneration());
        assertEquals(12L, row.activeCount());
        assertEquals(20L, row.soldCount());
        assertEquals(20, row.dtsMedian());
        assertEquals(10, row.dtsP25());
        assertEquals(34, row.dtsP75());
        assertEquals(new BigDecimal("20000"), row.priceMedian());
        assertEquals(new BigDecimal("21000"), row.askingMedian());
    }

    @Test
    void keepsNullAggregatesNullAndDefaultsNullCountsToZero() {
        DashboardOverviewProjection projection = Mockito.mock(DashboardOverviewProjection.class);
        Mockito.when(projection.getMake()).thenReturn("Audi");
        Mockito.when(projection.getModel()).thenReturn("A4");
        Mockito.when(projection.getComputedGeneration()).thenReturn("B9");
        Mockito.when(projection.getActiveCount()).thenReturn(3L);
        Mockito.when(projection.getSoldCount()).thenReturn(null);
        Mockito.when(projection.getDtsMedian()).thenReturn(null);

        Mockito.when(repository.findDashboardOverview(Mockito.anyInt())).thenReturn(List.of(projection));

        DashboardOverviewRow row = adapter.getDashboardOverview().getFirst();

        assertEquals(3L, row.activeCount());
        assertEquals(0L, row.soldCount());
        assertNull(row.dtsMedian());
        assertNull(row.priceMedian());
    }
}
