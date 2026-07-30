package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.bestsellercampaign;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import com.autolendio.autolendio_analytics.application.dto.bestseller.BestSellerRow;
import com.autolendio.autolendio_analytics.domain.port.out.admin.BestSellerRankingQueryPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class BestSellerRankingAdapter implements BestSellerRankingQueryPort {

    private final CarOfferAnalyticsRepository analyticsRepository;
    private final int windowDays;
    private final int minSoldCount;
    private final int topN;

    public BestSellerRankingAdapter(
            CarOfferAnalyticsRepository analyticsRepository,
            @Value("${analytics.best-sellers.window-days:30}") int windowDays,
            @Value("${analytics.best-sellers.min-sold-count:8}") int minSoldCount,
            @Value("${analytics.best-sellers.top-n:5}") int topN) {
        this.analyticsRepository = analyticsRepository;
        this.windowDays = windowDays;
        this.minSoldCount = minSoldCount;
        this.topN = topN;
    }

    @Override
    public List<BestSellerRow> findTopSellers() {
        return analyticsRepository.findBestSellers(windowDays, minSoldCount, topN).stream()
                .map(projection -> BestSellerRow.builder()
                        .make(projection.getMake())
                        .model(projection.getModel())
                        .generation(projection.getComputedGeneration())
                        .soldCount(projection.getSoldCount())
                        .priceMedian(projection.getPriceMedian())
                        .build())
                .toList();
    }
}
