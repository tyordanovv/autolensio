package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.bestsellercampaign;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import com.autolendio.autolendio_analytics.application.dto.bestseller.FastestMoverStory;
import com.autolendio.autolendio_analytics.application.dto.bestseller.LongStayerStory;
import com.autolendio.autolendio_analytics.domain.port.out.admin.BestSellerRankingQueryPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class BestSellerRankingAdapter implements BestSellerRankingQueryPort {

    private final CarOfferAnalyticsRepository analyticsRepository;
    private final int windowDays;
    private final int minSoldCount;
    private final double nearMedianBandPct;
    private final int staleDaysThreshold;
    private final int minStaleCount;

    public BestSellerRankingAdapter(
            CarOfferAnalyticsRepository analyticsRepository,
            @Value("${analytics.market-movers.window-days:30}") int windowDays,
            @Value("${analytics.market-movers.min-sold-count:8}") int minSoldCount,
            @Value("${analytics.market-movers.near-median-band-pct:0.05}") double nearMedianBandPct,
            @Value("${analytics.market-movers.stale-days-threshold:90}") int staleDaysThreshold,
            @Value("${analytics.market-movers.min-stale-count:2}") int minStaleCount) {
        this.analyticsRepository = analyticsRepository;
        this.windowDays = windowDays;
        this.minSoldCount = minSoldCount;
        this.nearMedianBandPct = nearMedianBandPct;
        this.staleDaysThreshold = staleDaysThreshold;
        this.minStaleCount = minStaleCount;
    }

    @Override
    public Optional<FastestMoverStory> findFastestMover() {
        return analyticsRepository.findFastestMover(windowDays, minSoldCount, nearMedianBandPct).stream()
                .findFirst()
                .map(projection -> FastestMoverStory.builder()
                        .make(projection.getMake())
                        .model(projection.getModel())
                        .generation(projection.getComputedGeneration())
                        .avgDaysToSell(projection.getAvgDaysToSell())
                        .soldCount(projection.getSoldCount())
                        .priceMedian(projection.getPriceMedian())
                        .nearMedianAvgDays(projection.getNearMedianAvgDays())
                        .aboveMedianAvgDays(projection.getAboveMedianAvgDays())
                        .build());
    }

    @Override
    public Optional<LongStayerStory> findLongestStayer() {
        return analyticsRepository.findLongestStayer(staleDaysThreshold, minStaleCount).stream()
                .findFirst()
                .map(projection -> LongStayerStory.builder()
                        .make(projection.getMake())
                        .model(projection.getModel())
                        .generation(projection.getComputedGeneration())
                        .staleCount(projection.getStaleCount())
                        .maxDaysListed(projection.getMaxDaysListed())
                        .priceGapPct(projection.getPriceGapPct())
                        .build());
    }
}
