package com.autolendio.autolendio_analytics.application.service;

import com.autolendio.autolendio_analytics.application.dto.dashboard.Activity90dView;
import com.autolendio.autolendio_analytics.application.dto.dashboard.PriceDistributionView;
import com.autolendio.autolendio_analytics.application.dto.dashboard.SoldPerformanceView;
import com.autolendio.autolendio_analytics.application.port.out.CarOfferDashboardAnalyticsQueryPort;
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
class DashboardQueryServiceTest {

    @Mock
    private CarOfferDashboardAnalyticsQueryPort analyticsQueryPort;

    @InjectMocks
    private DashboardQueryService service;

    @Test
    void shouldReturnSoldPerformance() {
        SoldPerformanceView view = new SoldPerformanceView("BMW", "320d", "G01", 10, 15);
        Mockito.when(analyticsQueryPort.getSoldPerformance()).thenReturn(List.of(view));

        List<SoldPerformanceView> result = service.getSoldPerformance();

        assertEquals(1, result.size());
        SoldPerformanceView first = result.getFirst();
        assertEquals("BMW", first.make());
        assertEquals("320d", first.model());
        assertEquals("G01", first.computedGeneration());
        assertEquals(10, first.soldUnits());
        assertEquals(15, first.avgDaysToSell());
    }

    @Test
    void shouldReturnActivityLast90Days() {
        Activity90dView view = new Activity90dView("Audi", "A4", "B9", 20, 5);
        Mockito.when(analyticsQueryPort.getActivityLast90Days()).thenReturn(List.of(view));

        List<Activity90dView> result = service.getActivityLast90Days();

        assertEquals(1, result.size());
        Activity90dView first = result.getFirst();
        assertEquals("Audi", first.make());
        assertEquals("A4", first.model());
        assertEquals("B9", first.computedGeneration());
        assertEquals(20L, first.active());
        assertEquals(5L, first.soldLast90d());
    }

    @Test
    void shouldReturnPriceDistribution() {
        PriceDistributionView view = new PriceDistributionView("Mercedes", "C-Class", "W206",
                new BigDecimal("20000"), new BigDecimal("25000"), new BigDecimal("30000"));
        Mockito.when(analyticsQueryPort.getPriceDistribution()).thenReturn(List.of(view));

        List<PriceDistributionView> result = service.getPriceDistribution();

        assertEquals(1, result.size());
        PriceDistributionView first = result.getFirst();
        assertEquals("Mercedes", first.make());
        assertEquals("C-Class", first.model());
        assertEquals("W206", first.computedGeneration());
        assertEquals(new BigDecimal("20000"), first.p25());
        assertEquals(new BigDecimal("25000"), first.median());
        assertEquals(new BigDecimal("30000"), first.p75());
    }
}