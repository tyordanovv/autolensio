package com.autolendio.autolendio_analytics.application.service.analytics;

import com.autolendio.autolendio_analytics.application.dto.dashboard.DashboardOverviewRow;
import com.autolendio.autolendio_analytics.application.dto.dashboard.DashboardRowView;
import com.autolendio.autolendio_analytics.domain.model.analytics.Confidence;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.CarOfferDashboardAnalyticsQueryPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class DashboardQueryServiceTest {

    @Mock
    private CarOfferDashboardAnalyticsQueryPort analyticsQueryPort;

    private DashboardQueryService service;

    @BeforeEach
    void setUp() {
        // trap thresholds: >= 10 actives and dtsMedian > 45
        service = new DashboardQueryService(
                analyticsQueryPort, new ConfigStatsFactory(5, 15, 5, 15, 12), 10, 45);
    }

    private DashboardOverviewRow row(long activeCount, long soldCount, Integer dtsMedian) {
        return new DashboardOverviewRow("BMW", "320d", "G01",
                activeCount, soldCount,
                dtsMedian, dtsMedian != null ? dtsMedian - 10 : null, dtsMedian != null ? dtsMedian + 10 : null,
                new BigDecimal("18000"), new BigDecimal("20000"), new BigDecimal("22000"),
                new BigDecimal("21000"), 60, 140);
    }

    @Test
    void mapsRowThroughStatsFactory() {
        Mockito.when(analyticsQueryPort.getDashboardOverview()).thenReturn(List.of(row(12, 20, 30)));

        List<DashboardRowView> result = service.getOverview();

        assertEquals(1, result.size());
        DashboardRowView view = result.getFirst();
        assertEquals("BMW", view.make());
        assertEquals("320d", view.model());
        assertEquals("G01", view.computedGeneration());
        assertEquals(20, view.stats().soldCount());
        assertEquals(12, view.stats().activeCount());
        assertEquals(30, view.stats().dtsMedian());
        assertEquals(Confidence.GREEN, view.stats().dtsConfidence());
        assertEquals(new BigDecimal("20000"), view.stats().priceMedian());
        assertEquals(5, view.stats().askingGapPct()); // 21000 vs 20000
    }

    @Test
    void redVelocityRowSerializesWithNullDtsButKeepsCounts() {
        Mockito.when(analyticsQueryPort.getDashboardOverview()).thenReturn(List.of(row(12, 3, 30)));

        DashboardRowView view = service.getOverview().getFirst();

        assertEquals(3, view.stats().soldCount());
        assertEquals(Confidence.RED, view.stats().dtsConfidence());
        assertNull(view.stats().dtsMedian());
        assertNull(view.stats().dtsP25());
        assertNull(view.stats().dtsP75());
    }

    @Test
    void flagsInventoryTrapWhenActivesHighAndMedianSlow() {
        Mockito.when(analyticsQueryPort.getDashboardOverview()).thenReturn(List.of(row(10, 20, 46)));

        assertTrue(service.getOverview().getFirst().inventoryTrap());
    }

    @Test
    void noTrapWhenActivesBelowThreshold() {
        Mockito.when(analyticsQueryPort.getDashboardOverview()).thenReturn(List.of(row(9, 20, 60)));

        assertFalse(service.getOverview().getFirst().inventoryTrap());
    }

    @Test
    void noTrapWhenMedianAtOrBelowThreshold() {
        Mockito.when(analyticsQueryPort.getDashboardOverview()).thenReturn(List.of(row(15, 20, 45)));

        assertFalse(service.getOverview().getFirst().inventoryTrap());
    }

    @Test
    void noTrapWhenVelocityIsRedEvenIfRawMedianSlow() {
        // 3 solds → RED → dtsMedian gated to null → an indefensible number can't flag a trap
        Mockito.when(analyticsQueryPort.getDashboardOverview()).thenReturn(List.of(row(30, 3, 90)));

        assertFalse(service.getOverview().getFirst().inventoryTrap());
    }
}
