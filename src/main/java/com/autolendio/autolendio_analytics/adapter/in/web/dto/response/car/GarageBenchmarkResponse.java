package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.car;

import com.autolendio.autolendio_analytics.application.dto.comparables.MarketAging;
import com.autolendio.autolendio_analytics.application.dto.comparables.MarketPriceBand;
import com.autolendio.autolendio_analytics.application.dto.dealer.GarageBenchmarkView;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import lombok.Builder;

import java.math.BigDecimal;

@Builder
public record GarageBenchmarkResponse(
        String source,
        Long itemId,
        String scope,
        long soldCount,
        long activeCount,
        String priceConfidence,
        String velocityConfidence,
        String verdict,
        BigDecimal askingPrice,
        BigDecimal marketLow,
        BigDecimal marketMid,
        BigDecimal marketHigh,
        String bandSource,
        Integer priceDeltaPct,
        Integer pricePercentile,
        Integer expectedDaysToSell,
        Integer expectedDaysToSellP75,
        Integer daysListed,
        Integer agePercentile,
        Integer medianDaysListed,
        Integer slowDaysListed,
        Integer stuckDaysListed,
        String agingVerdict,
        boolean aging,
        Integer purchasePrice,
        BigDecimal marginAtAsking,
        BigDecimal marginAtMarket,
        AnalyticsLink analyticsLink
) {

    /**
     * Everything the client needs to open the analytics detail page on the exact slice this
     * verdict was computed over. Sent as the resolved filter rather than a ready-made URL so
     * routing stays the frontend's business — but the values are not the client's to choose:
     * rebuilding them there would silently drift from the ladder the moment it changes.
     */
    @Builder
    public record AnalyticsLink(
            String make,
            String model,
            String generation,
            Integer minPs,
            Integer maxPs,
            Integer minYear,
            Integer maxYear,
            Integer minKm,
            Integer maxKm,
            String fuel,
            String gearbox,
            Boolean allWheelDrive
    ) {
        static AnalyticsLink from(CarOfferFilterQuery filter) {
            if (filter == null || filter.getGeneration() == null) {
                return null;
            }
            return AnalyticsLink.builder()
                    .make(filter.getMake())
                    .model(filter.getModel())
                    .generation(filter.getGeneration())
                    .minPs(filter.getMinPs())
                    .maxPs(filter.getMaxPs())
                    .minYear(filter.getMinYear())
                    .maxYear(filter.getMaxYear())
                    .minKm(filter.getMinKm())
                    .maxKm(filter.getMaxKm())
                    .fuel(filter.getEngine())
                    .gearbox(filter.getGearbox())
                    .allWheelDrive(filter.getAllWheelDrive())
                    .build();
        }
    }

    public static GarageBenchmarkResponse from(GarageBenchmarkView view) {
        MarketPriceBand band = view.marketBand();
        MarketAging aging = view.aging();
        return GarageBenchmarkResponse.builder()
                .source(view.source().name())
                .itemId(view.itemId())
                .scope(view.scope() != null ? view.scope().name() : null)
                .soldCount(view.soldCount())
                .activeCount(view.activeCount())
                .priceConfidence(view.priceConfidence() != null ? view.priceConfidence().name() : null)
                .velocityConfidence(view.velocityConfidence() != null ? view.velocityConfidence().name() : null)
                .verdict(view.verdict().name())
                .askingPrice(view.askingPrice())
                .marketLow(band != null ? band.low() : null)
                .marketMid(band != null ? band.mid() : null)
                .marketHigh(band != null ? band.high() : null)
                .bandSource(band != null ? band.source().name() : null)
                .priceDeltaPct(view.priceDeltaPct())
                .pricePercentile(view.pricePercentile())
                .expectedDaysToSell(view.expectedDaysToSell())
                .expectedDaysToSellP75(view.expectedDaysToSellP75())
                .daysListed(view.daysListed())
                .agePercentile(aging.agePercentile())
                .medianDaysListed(aging.medianDaysListed())
                .slowDaysListed(aging.slowDaysListed())
                .stuckDaysListed(aging.stuckDaysListed())
                .agingVerdict(aging.verdict().name())
                .aging(aging.longStayer())
                .purchasePrice(view.purchasePrice())
                .marginAtAsking(view.marginAtAsking())
                .marginAtMarket(view.marginAtMarket())
                .analyticsLink(AnalyticsLink.from(view.sliceFilter()))
                .build();
    }
}
