package com.autolendio.autolendio_analytics.application.service;

import com.autolendio.autolendio_analytics.application.dto.model.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SoldCarAnalyticsCalculatorTest {

    private final SoldCarAnalyticsCalculator calculator = new SoldCarAnalyticsCalculator();

    private static final LocalDate SOLD = LocalDate.of(2024, 6, 1);

    private SoldCarRaw row(String engine, String gearbox, Integer km, BigDecimal price, int daysToSell) {
        LocalDate created = daysToSell > 0 ? SOLD.minusDays(daysToSell) : null;
        return new SoldCarRaw(engine, gearbox, km, price, created, SOLD);
    }

    // ── fuelGearboxStats ────────────────────────────────────────────────────

    @Test
    void fuelGearboxStats_groupsAndSortsDescByCount() {
        var rows = List.of(
                row("Diesel", "Manual", 80000, new BigDecimal("15000"), 20),
                row("Diesel", "Manual", 90000, new BigDecimal("17000"), 10),
                row("Petrol", "Auto",   50000, new BigDecimal("25000"), 30)
        );

        List<FuelGearboxStatsView> result = calculator.fuelGearboxStats(rows);

        assertEquals(2, result.size());
        assertEquals("Diesel",  result.get(0).fuelType());
        assertEquals("Manual",  result.get(0).gearbox());
        assertEquals(2L,        result.get(0).listingsCount());
        assertEquals("Petrol",  result.get(1).fuelType());
        assertEquals(1L,        result.get(1).listingsCount());
    }

    @Test
    void fuelGearboxStats_roundsAvgPrice() {
        var rows = List.of(
                row("Diesel", "Manual", 80000, new BigDecimal("10000"), 10),
                row("Diesel", "Manual", 90000, new BigDecimal("10001"), 10)
        );

        List<FuelGearboxStatsView> result = calculator.fuelGearboxStats(rows);

        // avg = 10000.5 → rounded to 10001 (Math.round)
        assertEquals(new BigDecimal("10001"), result.getFirst().avgPrice());
    }

    @Test
    void fuelGearboxStats_rounds1DecimalForAvgDays() {
        var rows = List.of(
                row("Diesel", "Manual", 80000, new BigDecimal("10000"), 10),
                row("Diesel", "Manual", 90000, new BigDecimal("10000"), 11)
        );

        List<FuelGearboxStatsView> result = calculator.fuelGearboxStats(rows);

        // avg days = (10 + 11) / 2 = 10.5
        assertEquals(10.5, result.getFirst().avgDaysOnMarket());
    }

    @Test
    void fuelGearboxStats_treatsNullEngineAsUnknown() {
        var rows = List.of(
                row(null, "Manual", 80000, new BigDecimal("10000"), 10)
        );

        List<FuelGearboxStatsView> result = calculator.fuelGearboxStats(rows);

        assertEquals("unknown", result.getFirst().fuelType());
    }

    @Test
    void fuelGearboxStats_excludesRowsWithNullPrice() {
        var rows = List.of(
                row("Diesel", "Manual", 80000, null, 10),
                row("Petrol", "Auto",   50000, new BigDecimal("20000"), 10)
        );

        List<FuelGearboxStatsView> result = calculator.fuelGearboxStats(rows);

        assertEquals(1, result.size());
        assertEquals("Petrol", result.getFirst().fuelType());
    }

    @Test
    void fuelGearboxStats_excludesNullListingDateFromAvgDays() {
        // one row has no listingCreatedAt → does not count toward avgDays
        var withDate    = new SoldCarRaw("Diesel", "Manual", 80000, new BigDecimal("10000"), SOLD.minusDays(20), SOLD);
        var withoutDate = new SoldCarRaw("Diesel", "Manual", 90000, new BigDecimal("10000"), null, SOLD);

        List<FuelGearboxStatsView> result = calculator.fuelGearboxStats(List.of(withDate, withoutDate));

        // avgDays should be based only on the row that has a date
        assertEquals(20.0, result.getFirst().avgDaysOnMarket());
    }

    // ── velocityByPriceBucket ───────────────────────────────────────────────

    @Test
    void velocityByPriceBucket_bucketBoundary_below2k() {
        var rows = List.of(row("D", "M", 0, new BigDecimal("1999"), 10));
        assertEquals("0-2k", calculator.velocityByPriceBucket(rows).getFirst().priceBucket());
    }

    @Test
    void velocityByPriceBucket_bucketBoundary_exactly2k() {
        var rows = List.of(row("D", "M", 0, new BigDecimal("2000"), 10));
        assertEquals("2-3k", calculator.velocityByPriceBucket(rows).getFirst().priceBucket());
    }

    @Test
    void velocityByPriceBucket_above50k() {
        var rows = List.of(row("D", "M", 0, new BigDecimal("55000"), 10));
        assertEquals("50k+", calculator.velocityByPriceBucket(rows).getFirst().priceBucket());
    }

    @Test
    void velocityByPriceBucket_sortsByAvgDaysAsc() {
        var rows = List.of(
                row("D", "M", 0, new BigDecimal("5500"),  30),
                row("D", "M", 0, new BigDecimal("5800"),  30),
                row("D", "M", 0, new BigDecimal("11000"), 10)
        );

        List<PriceVelocityView> result = calculator.velocityByPriceBucket(rows);

        // "10-12k" avgDays=10 before "5-6k" avgDays=30
        assertEquals("10-12k", result.get(0).priceBucket());
        assertEquals("5-6k",   result.get(1).priceBucket());
    }

    @Test
    void velocityByPriceBucket_excludesNullPrice() {
        var rows = List.of(
                row("D", "M", 0, null, 10),
                row("D", "M", 0, new BigDecimal("5000"), 10)
        );

        assertEquals(1, calculator.velocityByPriceBucket(rows).size());
    }

    // ── velocityByMileage ───────────────────────────────────────────────────

    @Test
    void velocityByMileage_bucketBoundary_below10k() {
        var rows = List.of(row("D", "M", 9999, new BigDecimal("5000"), 10));
        assertEquals("0-10k", calculator.velocityByMileage(rows).getFirst().mileageRange());
    }

    @Test
    void velocityByMileage_bucketBoundary_exactly10k() {
        var rows = List.of(row("D", "M", 10000, new BigDecimal("5000"), 10));
        assertEquals("10-20k", calculator.velocityByMileage(rows).getFirst().mileageRange());
    }

    @Test
    void velocityByMileage_above250k() {
        var rows = List.of(row("D", "M", 300000, new BigDecimal("5000"), 10));
        assertEquals("250k+", calculator.velocityByMileage(rows).getFirst().mileageRange());
    }

    @Test
    void velocityByMileage_sortsByAvgDaysAsc() {
        var rows = List.of(
                row("D", "M", 50000,  new BigDecimal("5000"), 60),
                row("D", "M", 50000,  new BigDecimal("5000"), 60),
                row("D", "M", 200000, new BigDecimal("3000"), 15)
        );

        List<MileageVelocityView> result = calculator.velocityByMileage(rows);

        assertEquals("180-200k", result.get(0).mileageRange());
        assertEquals("40-50k",   result.get(1).mileageRange());
    }

    @Test
    void velocityByMileage_excludesNullKm() {
        var rows = List.of(
                new SoldCarRaw("D", "M", null, new BigDecimal("5000"), SOLD.minusDays(10), SOLD),
                row("D", "M", 50000, new BigDecimal("5000"), 10)
        );

        assertEquals(1, calculator.velocityByMileage(rows).size());
    }

    // ── soldUnitsTrend ──────────────────────────────────────────────────────

    @Test
    void soldUnitsTrend_groupsByDateAndSortsAsc() {
        LocalDate d1 = LocalDate.of(2024, 1, 1);
        LocalDate d2 = LocalDate.of(2024, 1, 10);

        var rows = List.of(
                new SoldCarRaw("D", "M", 50000, new BigDecimal("5000"), d1.minusDays(20), d1),
                new SoldCarRaw("D", "M", 60000, new BigDecimal("6000"), d1.minusDays(15), d1),
                new SoldCarRaw("P", "A", 30000, new BigDecimal("8000"), d2.minusDays(10), d2)
        );

        List<SoldUnitsTrendView> result = calculator.soldUnitsTrend(rows);

        assertEquals(2, result.size());
        assertEquals(d1, result.get(0).date());
        assertEquals(2L, result.get(0).soldUnits());
        assertEquals(d2, result.get(1).date());
        assertEquals(1L, result.get(1).soldUnits());
    }

    @Test
    void soldUnitsTrend_emptyInput_returnsEmpty() {
        assertTrue(calculator.soldUnitsTrend(List.of()).isEmpty());
    }
}
