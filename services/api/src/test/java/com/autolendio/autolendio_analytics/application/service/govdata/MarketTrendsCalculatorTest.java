package com.autolendio.autolendio_analytics.application.service.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.DimensionCount;
import com.autolendio.autolendio_analytics.domain.model.govdata.VehicleCondition;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarketTrendsCalculatorTest {

    /** Flat 1,000 a month, except July at 1,200: every July ratio is 1200 / (1000 + 200/12). */
    private static Map<LocalDate, Long> series(LocalDate from, int months) {
        Map<LocalDate, Long> out = new HashMap<>();
        for (int i = 0; i < months; i++) {
            LocalDate m = from.plusMonths(i);
            out.put(m, m.getMonthValue() == 7 ? 1200L : 1000L);
        }
        return out;
    }

    @Test
    void julyStandsOutAndFactorsAverageToOne() {
        var s = MarketTrendsCalculator.seasonality(series(LocalDate.of(2021, 1, 1), 48));

        assertEquals(12, s.factors().size());
        assertTrue(s.years() >= 2);
        double july = s.factors().get(6).factor();
        double jan = s.factors().get(0).factor();
        assertTrue(july > 1.15 && july < 1.2, "july " + july);
        assertTrue(jan < 1.0);
        assertEquals(12.0, s.factors().stream().mapToDouble(f -> f.factor()).sum(), 0.01);
    }

    @Test
    void tooLittleHistoryGivesNoCalendar() {
        var s = MarketTrendsCalculator.seasonality(series(LocalDate.of(2025, 1, 1), 20));

        assertTrue(s.factors().isEmpty());
    }

    @Test
    void aMissingMonthBreaksTheAveragesAroundIt() {
        // Six years like the real series, with the bridged Jan/Feb 2022 gap: those windows drop out, the rest stays.
        Map<LocalDate, Long> monthly = series(LocalDate.of(2020, 10, 1), 72);
        monthly.remove(LocalDate.of(2022, 2, 1));

        var s = MarketTrendsCalculator.seasonality(monthly);
        assertEquals(12, s.factors().size());
        assertTrue(s.years() < 5);
    }

    @Test
    void fuelSharesGroupMvrCodes() {
        List<DimensionCount> rows = List.of(
                new DimensionCount("ДИЗЕЛ", VehicleCondition.USED, 60),
                new DimensionCount("БЕНЗИН", VehicleCondition.USED, 30),
                new DimensionCount("БЕНЗИН/ЕЛЕКТРИЧЕСТВО", VehicleCondition.USED, 6),
                new DimensionCount("ЕЛЕКТРОДВИГАТЕЛ", VehicleCondition.USED, 4));

        assertEquals(6.0, MarketTrendsCalculator.fuelShare(rows, "Хибрид"));
        assertEquals(4.0, MarketTrendsCalculator.fuelShare(rows, "Електрически"));
        assertEquals(60.0, MarketTrendsCalculator.fuelShare(rows, "Дизел"));
        assertNull(MarketTrendsCalculator.fuelShare(List.of(), "Дизел"));
    }

    @Test
    void over10ShareLeavesOutTheNewCarBand() {
        List<DimensionCount> rows = List.of(
                new DimensionCount("до 6 мес.", VehicleCondition.ALL, 500),
                new DimensionCount("над 6 мес. до 5 год.", VehicleCondition.ALL, 100),
                new DimensionCount("над 5 год. до 10 год.", VehicleCondition.ALL, 200),
                new DimensionCount("над 10 год.", VehicleCondition.ALL, 700));

        assertEquals(70.0, MarketTrendsCalculator.over10Share(rows));
    }

    @Test
    void aSingleParsedAgeBandIsNotAShare() {
        assertNull(MarketTrendsCalculator.over10Share(List.of(
                new DimensionCount("над 10 год.", VehicleCondition.ALL, 700))));
    }
}
