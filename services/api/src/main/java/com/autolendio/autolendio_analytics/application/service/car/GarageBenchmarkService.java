package com.autolendio.autolendio_analytics.application.service.car;

import com.autolendio.autolendio_analytics.application.comparables.ComparableSlice;
import com.autolendio.autolendio_analytics.application.comparables.ComparableSliceResolver;
import com.autolendio.autolendio_analytics.application.comparables.ComparableSpec;
import com.autolendio.autolendio_analytics.application.comparables.MarketAgingResolver;
import com.autolendio.autolendio_analytics.application.comparables.MarketPriceBandResolver;
import com.autolendio.autolendio_analytics.application.dto.comparables.MarketAging;
import com.autolendio.autolendio_analytics.application.dto.comparables.MarketPriceBand;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportedOfferView;
import com.autolendio.autolendio_analytics.application.dto.dealer.GarageBenchmarkView;
import com.autolendio.autolendio_analytics.application.dto.dealer.GarageBenchmarkView.Source;
import com.autolendio.autolendio_analytics.application.dto.dealer.GarageBenchmarkView.Verdict;
import com.autolendio.autolendio_analytics.domain.model.car.DealerCar;
import com.autolendio.autolendio_analytics.domain.model.car.DealerCarStatus;
import com.autolendio.autolendio_analytics.domain.port.in.car.GarageBenchmarkUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.car.DealerCarQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.DealerImportedOfferQueryPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Scores a dealer's own inventory against the market — the answer to "which of my cars are
 * mispriced, and what will that cost me in days".
 *
 * <p>Deliberately built out of the pieces that already exist rather than a second statistics
 * path: comparables come from {@link ComparableSliceResolver}, the displayed band from
 * {@link MarketPriceBandResolver}, and the long-stayer call from {@link MarketAgingResolver} —
 * the same shared components behind the public consumer report. A dealer and a consumer asking
 * about the same car therefore cannot be shown different numbers, and the relist-churn guard on
 * "sold" prices applies here too — which matters more for a dealer, since dealers are the ones
 * generating that churn.
 *
 * <p>Price and time are answered by <em>different</em> populations on purpose. The verdict on
 * price comes from the band, which leans on recorded sales; the verdict on time comes from the
 * live listings, because a car that has not sold cannot honestly be measured against cars that
 * did. Both are reported, and {@code expectedDaysToSell} stays alongside them as the separate
 * "how long until this sells" estimate it always was.
 *
 * <p><b>No usage tracking.</b> These are not user-initiated model queries: one garage view
 * would otherwise record a dozen of them and destroy the demand signal that
 * {@code user_analytics_usage} exists to collect.
 */
@Service
@Slf4j
public class GarageBenchmarkService implements GarageBenchmarkUseCase {

    private final ComparableSliceResolver sliceResolver;
    private final MarketPriceBandResolver bandResolver;
    private final MarketAgingResolver agingResolver;
    private final DealerImportedOfferQueryPort importedOfferQueryPort;
    private final DealerCarQueryPort dealerCarQueryPort;
    private final int atMarketPct;
    private final int offMarketPct;

    public GarageBenchmarkService(
            ComparableSliceResolver sliceResolver,
            MarketPriceBandResolver bandResolver,
            MarketAgingResolver agingResolver,
            DealerImportedOfferQueryPort importedOfferQueryPort,
            DealerCarQueryPort dealerCarQueryPort,
            @Value("${analytics.garage.at-market-pct:3}") int atMarketPct,
            @Value("${analytics.garage.off-market-pct:10}") int offMarketPct) {
        this.sliceResolver = sliceResolver;
        this.bandResolver = bandResolver;
        this.agingResolver = agingResolver;
        this.importedOfferQueryPort = importedOfferQueryPort;
        this.dealerCarQueryPort = dealerCarQueryPort;
        this.atMarketPct = atMarketPct;
        this.offMarketPct = offMarketPct;
    }

    @Override
    public List<GarageBenchmarkView> benchmarkGarage(String userId) {
        List<GarageBenchmarkView> benchmarks = new ArrayList<>();

        for (DealerImportedOfferView offer : importedOfferQueryPort.findByUserId(userId)) {
            if (offer.forSale()) {
                benchmarks.add(benchmark(Source.IMPORTED, offer.id(), specOf(offer),
                        offer.lastPrice(), offer.purchasePrice(), daysListed(offer)));
            }
        }
        for (DealerCar car : dealerCarQueryPort.findByUserId(userId)) {
            if (car.getStatus() != DealerCarStatus.SOLD) {
                benchmarks.add(benchmark(Source.MANUAL, car.getId(), specOf(car),
                        toDecimal(car.getPrice()), car.getPurchasePrice(), daysListed(car)));
            }
        }

        log.debug("Benchmarked {} garage cars for user {}", benchmarks.size(), userId);
        return benchmarks;
    }

    /**
     * @param spec null when the car lacks the attributes a slice needs (no generation, no year),
     *             which is possible on hand-entered rows — those get an honest
     *             {@link Verdict#INSUFFICIENT_DATA} rather than a verdict from the wrong population
     */
    private GarageBenchmarkView benchmark(Source source,
                                          Long itemId,
                                          ComparableSpec spec,
                                          BigDecimal askingPrice,
                                          Integer purchasePrice,
                                          Integer daysListed) {
        GarageBenchmarkView.GarageBenchmarkViewBuilder builder = GarageBenchmarkView.builder()
                .source(source)
                .itemId(itemId)
                .askingPrice(askingPrice)
                .purchasePrice(purchasePrice)
                .daysListed(daysListed)
                .aging(MarketAging.unknown(daysListed, 0))
                .verdict(Verdict.INSUFFICIENT_DATA);

        if (spec == null) {
            return builder.build();
        }

        ComparableSliceResolver.Resolution resolution = sliceResolver.resolve(spec);
        ComparableSlice slice = resolution.accepted();

        MarketPriceBand band = slice.hasPriceSignal()
                ? bandResolver.resolve(slice.stats(), slice.soldPrices(), slice.askingPrices(),
                        resolution.generation().stats())
                : null;

        Integer deltaPct = deltaPct(askingPrice, band);
        Integer expectedP75 = slice.stats().dtsP75();

        return builder
                .scope(slice.scope())
                .sliceFilter(slice.filter())
                .soldCount(slice.stats().soldCount())
                .activeCount(slice.stats().activeCount())
                .priceConfidence(slice.stats().priceConfidence())
                .velocityConfidence(slice.stats().dtsConfidence())
                .marketBand(band)
                .priceDeltaPct(deltaPct)
                .pricePercentile(pricePercentile(askingPrice, slice))
                .expectedDaysToSell(slice.stats().dtsMedian())
                .expectedDaysToSellP75(expectedP75)
                .aging(agingResolver.resolve(resolution, daysListed))
                .marginAtAsking(margin(askingPrice, purchasePrice))
                .marginAtMarket(band != null ? margin(band.mid(), purchasePrice) : null)
                .verdict(verdict(deltaPct))
                .build();
    }

    // ── scoring ──────────────────────────────────────────────────────

    private Verdict verdict(Integer deltaPct) {
        if (deltaPct == null) {
            return Verdict.INSUFFICIENT_DATA;
        }
        if (deltaPct <= -offMarketPct) return Verdict.UNDERPRICED;
        if (deltaPct < -atMarketPct)   return Verdict.BELOW_MARKET;
        if (deltaPct <= atMarketPct)   return Verdict.AT_MARKET;
        if (deltaPct < offMarketPct)   return Verdict.ABOVE_MARKET;
        return Verdict.OVERPRICED;
    }

    private static Integer deltaPct(BigDecimal askingPrice, MarketPriceBand band) {
        if (askingPrice == null || band == null || band.mid() == null || band.mid().signum() == 0) {
            return null;
        }
        return askingPrice.subtract(band.mid())
                .multiply(BigDecimal.valueOf(100))
                .divide(band.mid(), 0, RoundingMode.HALF_UP)
                .intValue();
    }

    /**
     * Where this asking price sits among the slice's live asking prices. Uses actives only,
     * never sold prices: this is the "what is a buyer comparing me against on the results page
     * today" number, and mixing in historical sales would blur exactly that.
     */
    private static Integer pricePercentile(BigDecimal askingPrice, ComparableSlice slice) {
        if (askingPrice == null) {
            return null;
        }
        List<BigDecimal> asking = slice.askingPrices().stream().filter(java.util.Objects::nonNull).toList();
        if (asking.isEmpty()) {
            return null;
        }
        long atOrBelow = asking.stream().filter(price -> price.compareTo(askingPrice) <= 0).count();
        return (int) Math.round(100.0 * atOrBelow / asking.size());
    }

    private static BigDecimal margin(BigDecimal price, Integer purchasePrice) {
        if (price == null || purchasePrice == null) {
            return null;
        }
        return price.subtract(BigDecimal.valueOf(purchasePrice));
    }

    // ── spec extraction ──────────────────────────────────────────────

    private static ComparableSpec specOf(DealerImportedOfferView offer) {
        if (offer.generation() == null || offer.year() == null) {
            return null;
        }
        return new ComparableSpec(
                offer.make(), offer.model(), offer.generation(),
                offer.year(), offer.km(), offer.ps(),
                offer.fuel(), offer.allWheelDrive());
    }

    private static ComparableSpec specOf(DealerCar car) {
        // A hand-entered row may have no generation; without one the only slice available is the
        // whole model, which is not the population the analytics page would show for this car.
        if (car.getGeneration() == null || car.getGeneration().isBlank() || car.getYear() == null) {
            return null;
        }
        return new ComparableSpec(
                car.getMake(), car.getModel(), car.getGeneration(),
                car.getYear(), car.getKm(), car.getPs(),
                car.getFuelType(), car.getAwd());
    }

    private static Integer daysListed(DealerImportedOfferView offer) {
        return daysSince(offer.listedAt());
    }

    private static Integer daysListed(DealerCar car) {
        return car.getPublishedAt() == null
                ? null
                : daysSince(LocalDate.ofInstant(car.getPublishedAt(), ZoneId.systemDefault()));
    }

    private static Integer daysSince(LocalDate from) {
        if (from == null) {
            return null;
        }
        LocalDate today = LocalDate.now();
        return from.isAfter(today) ? null : (int) ChronoUnit.DAYS.between(from, today);
    }

    private static BigDecimal toDecimal(Integer value) {
        return value != null ? BigDecimal.valueOf(value) : null;
    }
}
