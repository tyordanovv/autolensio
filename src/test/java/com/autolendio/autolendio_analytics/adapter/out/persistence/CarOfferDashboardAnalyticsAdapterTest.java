package com.autolendio.autolendio_analytics.adapter.out.persistence;

import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.caroffer.CarOfferDashboardAnalyticsAdapter;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dashboard.Activity90dProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dashboard.PriceDistributionProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dashboard.SoldPerformanceProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import com.autolendio.autolendio_analytics.application.dto.dashboard.Activity90dView;
import com.autolendio.autolendio_analytics.application.dto.dashboard.PriceDistributionView;
import com.autolendio.autolendio_analytics.application.dto.dashboard.SoldPerformanceView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(MockitoExtension.class)
class CarOfferDashboardAnalyticsAdapterTest {

    @Mock
    private CarOfferAnalyticsRepository repository;

    @InjectMocks
    private CarOfferDashboardAnalyticsAdapter adapter;

    @Test
    void shouldMapSoldPerformanceProjectionToView() {
        SoldPerformanceProjection projection = Mockito.mock(SoldPerformanceProjection.class);
        Mockito.when(projection.getMake()).thenReturn("BMW");
        Mockito.when(projection.getModel()).thenReturn("320d");
        Mockito.when(projection.getComputedGeneration()).thenReturn("G01");
        Mockito.when(projection.getSoldUnits()).thenReturn(10L);
        Mockito.when(projection.getAvgDaysToSell()).thenReturn(15);

        Mockito.when(repository.findSoldPerformance()).thenReturn(List.of(projection));

        List<SoldPerformanceView> result = adapter.getSoldPerformance();

        assertEquals(1, result.size(), "Should return one SoldPerformanceView");
        SoldPerformanceView view = result.getFirst();
        assertEquals("BMW", view.make());
        assertEquals("320d", view.model());
        assertEquals("G01", view.computedGeneration());
        assertEquals(10, view.soldUnits());
        assertEquals(15, view.avgDaysToSell());
    }

    @Test
    void shouldMapActivity90dProjectionToView() {
        Activity90dProjection projection = Mockito.mock(Activity90dProjection.class);
        Mockito.when(projection.getMake()).thenReturn("Audi");
        Mockito.when(projection.getModel()).thenReturn("A4");
        Mockito.when(projection.getComputedGeneration()).thenReturn("B9");
        Mockito.when(projection.getActive()).thenReturn(20L);
        Mockito.when(projection.getSoldLast90d()).thenReturn(5L);

        Mockito.when(repository.findActivityLast90Days()).thenReturn(List.of(projection));

        List<Activity90dView> result = adapter.getActivityLast90Days();

        assertEquals(1, result.size());
        Activity90dView view = result.getFirst();
        assertEquals("Audi", view.make());
        assertEquals("A4", view.model());
        assertEquals("B9", view.computedGeneration());
        assertEquals(20L, view.active());
        assertEquals(5L, view.soldLast90d());
    }

    @Test
    void shouldMapPriceDistributionProjectionToView() {
        PriceDistributionProjection projection = Mockito.mock(PriceDistributionProjection.class);
        Mockito.when(projection.getMake()).thenReturn("Mercedes");
        Mockito.when(projection.getModel()).thenReturn("C-Class");
        Mockito.when(projection.getComputedGeneration()).thenReturn("W206");
        Mockito.when(projection.getP25()).thenReturn(new BigDecimal("20000"));
        Mockito.when(projection.getMedian()).thenReturn(new BigDecimal("25000"));
        Mockito.when(projection.getP75()).thenReturn(new BigDecimal("30000"));

        Mockito.when(repository.findPriceDistribution()).thenReturn(List.of(projection));

        List<PriceDistributionView> result = adapter.getPriceDistribution();

        assertEquals(1, result.size());
        PriceDistributionView view = result.getFirst();
        assertEquals("Mercedes", view.make());
        assertEquals("C-Class", view.model());
        assertEquals("W206", view.computedGeneration());
        assertEquals(new BigDecimal("20000"), view.p25());
        assertEquals(new BigDecimal("25000"), view.median());
        assertEquals(new BigDecimal("30000"), view.p75());
    }
}