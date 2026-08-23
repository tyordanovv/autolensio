package com.autolendio.autolendio_analytics.application.service.car;

import com.autolendio.autolendio_analytics.application.comparables.ComparableScope;
import com.autolendio.autolendio_analytics.application.comparables.ComparableSliceResolver;
import com.autolendio.autolendio_analytics.application.comparables.MarketPriceBandResolver;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportedOfferView;
import com.autolendio.autolendio_analytics.application.dto.dealer.GarageBenchmarkView;
import com.autolendio.autolendio_analytics.application.dto.dealer.GarageBenchmarkView.Verdict;
import com.autolendio.autolendio_analytics.application.dto.model.ActiveCarRaw;
import com.autolendio.autolendio_analytics.application.dto.model.SoldCarRaw;
import com.autolendio.autolendio_analytics.application.service.analytics.ConfigStatsFactory;
import com.autolendio.autolendio_analytics.application.service.analytics.SoldCarAnalyticsCalculator;
import com.autolendio.autolendio_analytics.domain.model.car.DealerCar;
import com.autolendio.autolendio_analytics.domain.model.car.DealerCarStatus;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.CarOfferModelAnalyticsQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.DealerCarQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.DealerImportedOfferQueryPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GarageBenchmarkServiceTest {

    private static final String USER = "dealer-1";

    @Mock private CarOfferModelAnalyticsQueryPort analyticsQueryPort;
    @Mock private CarGenerationQueryPort generationQueryPort;
    @Mock private DealerImportedOfferQueryPort importedOfferQueryPort;
    @Mock private DealerCarQueryPort dealerCarQueryPort;

    private GarageBenchmarkService service;

    @BeforeEach
    void setUp() {
        service = new GarageBenchmarkService(
                new ComparableSliceResolver(
                        analyticsQueryPort,
                        generationQueryPort,
                        new SoldCarAnalyticsCalculator(new ConfigStatsFactory(5, 15, 5, 15)),
                        250_000,
                        300_000),
                new MarketPriceBandResolver(8, 8.0),
                importedOfferQueryPort,
                dealerCarQueryPort,
                3,
                10);
        when(importedOfferQueryPort.findByUserId(USER)).thenReturn(List.of());
        when(dealerCarQueryPort.findByUserId(USER)).thenReturn(List.of());
    }

    @Test
    void pricesAtTheBandMedianReadAsAtMarket() {
        marketOf(10, "20000");
        importedOffer(offer(1L, new BigDecimal("18400"), true, LocalDate.now().minusDays(5), null));

        GarageBenchmarkView benchmark = only();

        // 10 live listings at 20 000, no usable sold sample -> band anchors at 20 000 x 0.92
        assertEquals(new BigDecimal("18400"), benchmark.marketBand().mid());
        assertEquals(0, benchmark.priceDeltaPct());
        assertEquals(Verdict.AT_MARKET, benchmark.verdict());
    }

    @Test
    void wellAboveTheBandMedianReadsAsOverpriced() {
        marketOf(10, "20000");
        importedOffer(offer(1L, new BigDecimal("23000"), true, LocalDate.now().minusDays(5), null));

        GarageBenchmarkView benchmark = only();

        assertEquals(25, benchmark.priceDeltaPct());   // 23 000 vs 18 400
        assertEquals(Verdict.OVERPRICED, benchmark.verdict());
    }

    @Test
    void wellBelowTheBandMedianReadsAsUnderpriced() {
        marketOf(10, "20000");
        importedOffer(offer(1L, new BigDecimal("15000"), true, LocalDate.now().minusDays(5), null));

        GarageBenchmarkView benchmark = only();

        assertEquals(-18, benchmark.priceDeltaPct());
        assertEquals(Verdict.UNDERPRICED, benchmark.verdict());
    }

    @Test
    void percentileRanksTheCarAgainstLiveListingsOnly() {
        // 10 live listings from 10 000 to 19 000 in 1 000 steps
        when(analyticsQueryPort.findSoldOffers(any())).thenReturn(List.of());
        when(analyticsQueryPort.findActiveOffers(any())).thenReturn(
                IntStream.range(0, 10)
                        .mapToObj(i -> new ActiveCarRaw("diesel", "manual", 150_000,
                                BigDecimal.valueOf(10_000 + i * 1_000L)))
                        .toList());
        importedOffer(offer(1L, new BigDecimal("15000"), true, LocalDate.now().minusDays(5), null));

        // 6 of the 10 listings are at or below 15 000
        assertEquals(60, only().pricePercentile());
    }

    @Test
    void thinMarketYieldsInsufficientDataRatherThanAGuess() {
        when(analyticsQueryPort.findSoldOffers(any())).thenReturn(List.of());
        when(analyticsQueryPort.findActiveOffers(any())).thenReturn(List.of(
                new ActiveCarRaw("diesel", "manual", 150_000, new BigDecimal("20000"))));
        importedOffer(offer(1L, new BigDecimal("20000"), true, LocalDate.now().minusDays(5), null));

        GarageBenchmarkView benchmark = only();

        assertEquals(Verdict.INSUFFICIENT_DATA, benchmark.verdict());
        assertNull(benchmark.marketBand());
        assertNull(benchmark.priceDeltaPct());
    }

    @Test
    void agingFlagsOnlyListingsPastTheSlowEndOfTheirSlice() {
        // 20 sales that each took 20 days -> median and p75 both 20
        soldMarket(20, 20);
        importedOffer(offer(1L, new BigDecimal("12000"), true, LocalDate.now().minusDays(21), null));
        importedOffer(offer(2L, new BigDecimal("12000"), true, LocalDate.now().minusDays(10), null));

        List<GarageBenchmarkView> benchmarks = service.benchmarkGarage(USER);

        assertEquals(20, benchmarks.get(0).expectedDaysToSell());
        assertTrue(benchmarks.get(0).aging());
        assertFalse(benchmarks.get(1).aging());
    }

    @Test
    void delistedImportsAndSoldManualCarsAreLeftOut() {
        marketOf(10, "20000");
        importedOffer(offer(1L, new BigDecimal("18400"), false, LocalDate.now().minusDays(40), null));
        when(dealerCarQueryPort.findByUserId(USER)).thenReturn(List.of(
                manualCar(7L, DealerCarStatus.SOLD),
                manualCar(8L, DealerCarStatus.WAITING)));

        List<GarageBenchmarkView> benchmarks = service.benchmarkGarage(USER);

        assertEquals(1, benchmarks.size());
        assertEquals(GarageBenchmarkView.Source.MANUAL, benchmarks.get(0).source());
        assertEquals(8L, benchmarks.get(0).itemId());
    }

    @Test
    void manualCarWithoutAGenerationGetsNoVerdictAndNoDeepLink() {
        marketOf(10, "20000");
        when(dealerCarQueryPort.findByUserId(USER)).thenReturn(List.of(
                manualCar(8L, DealerCarStatus.WAITING).toBuilder().generation(null).build()));

        GarageBenchmarkView benchmark = only();

        assertEquals(Verdict.INSUFFICIENT_DATA, benchmark.verdict());
        assertNull(benchmark.sliceFilter());
        assertNull(benchmark.scope());
    }

    @Test
    void sliceFilterIsCarriedOutSoTheDeepLinkReproducesTheVerdict() {
        marketOf(10, "20000");
        importedOffer(offer(1L, new BigDecimal("18400"), true, LocalDate.now().minusDays(5), null));

        GarageBenchmarkView benchmark = only();

        assertNotNull(benchmark.sliceFilter());
        assertEquals("F30", benchmark.sliceFilter().getGeneration());
        assertEquals(2015, benchmark.sliceFilter().getMinYear());   // 2016 ± 1
        assertEquals(2017, benchmark.sliceFilter().getMaxYear());
        assertEquals(125_000, benchmark.sliceFilter().getMinKm());  // 150 000 ± 25 000
        assertEquals(175_000, benchmark.sliceFilter().getMaxKm());
        assertEquals("diesel", benchmark.sliceFilter().getEngine());
        // PS was known and the band held, so the tightest rung is the spec one
        assertEquals(ComparableScope.SPEC, benchmark.scope());
    }

    @Test
    void marginIsReportedBothAtTheAskingPriceAndAtTheMarketPrice() {
        marketOf(10, "20000");
        importedOffer(offer(1L, new BigDecimal("23000"), true, LocalDate.now().minusDays(5), 16_000));

        GarageBenchmarkView benchmark = only();

        assertEquals(new BigDecimal("7000"), benchmark.marginAtAsking());
        assertEquals(new BigDecimal("2400"), benchmark.marginAtMarket());
    }

    @Test
    void marginIsNullWhenTheDealerHasNotRecordedACost() {
        marketOf(10, "20000");
        importedOffer(offer(1L, new BigDecimal("23000"), true, LocalDate.now().minusDays(5), null));

        assertNull(only().marginAtAsking());
        assertNull(only().marginAtMarket());
    }

    // ── fixtures ─────────────────────────────────────────────────────

    private GarageBenchmarkView only() {
        List<GarageBenchmarkView> benchmarks = service.benchmarkGarage(USER);
        assertEquals(1, benchmarks.size());
        return benchmarks.get(0);
    }

    /** A market of live listings at one price and no sold history. */
    private void marketOf(int activeCount, String price) {
        when(analyticsQueryPort.findSoldOffers(any())).thenReturn(List.of());
        when(analyticsQueryPort.findActiveOffers(any())).thenReturn(
                IntStream.range(0, activeCount)
                        .mapToObj(i -> new ActiveCarRaw("diesel", "manual", 150_000, new BigDecimal(price)))
                        .toList());
    }

    /** A market whose sales all took the same number of days. */
    private void soldMarket(int soldCount, int daysToSell) {
        LocalDate delistedAt = LocalDate.now().minusDays(3);
        when(analyticsQueryPort.findSoldOffers(any())).thenReturn(
                IntStream.range(0, soldCount)
                        .mapToObj(i -> new SoldCarRaw("diesel", "manual", 150_000, new BigDecimal("12000"),
                                delistedAt.minusDays(daysToSell), delistedAt))
                        .toList());
        when(analyticsQueryPort.findActiveOffers(any())).thenReturn(List.of());
    }

    private final List<DealerImportedOfferView> importedOffers = new java.util.ArrayList<>();

    private void importedOffer(DealerImportedOfferView offer) {
        importedOffers.add(offer);
        when(importedOfferQueryPort.findByUserId(USER)).thenReturn(List.copyOf(importedOffers));
    }

    private static DealerImportedOfferView offer(Long id, BigDecimal price, boolean forSale,
                                                 LocalDate listedAt, Integer purchasePrice) {
        return new DealerImportedOfferView(
                id, 100L + id, "pid-" + id, "BMW", "3 Series", "320d",
                "F30", 2016, 150_000, 190, "diesel", "automatic", false,
                price, forSale, listedAt, forSale ? null : LocalDate.now(),
                null, "https://mobile.bg/pcgi/x", purchasePrice, Instant.now());
    }

    private static DealerCar manualCar(Long id, DealerCarStatus status) {
        return DealerCar.builder()
                .id(id)
                .userId(USER)
                .make("BMW")
                .model("3 Series")
                .generation("F30")
                .year(2016)
                .km(150_000)
                .ps(190)
                .fuelType("diesel")
                .gearbox("automatic")
                .awd(false)
                .price(18_400)
                .status(status)
                .build();
    }
}
