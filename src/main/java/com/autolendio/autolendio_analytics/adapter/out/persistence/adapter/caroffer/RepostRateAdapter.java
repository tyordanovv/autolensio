package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.caroffer;

import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dealer.RepostRateProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import com.autolendio.autolendio_analytics.application.dto.dealer.RepostRateView;
import com.autolendio.autolendio_analytics.domain.port.out.admin.RepostRateQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RepostRateAdapter implements RepostRateQueryPort {

    private final CarOfferAnalyticsRepository repository;

    @Override
    public RepostRateView measure(int windowDays, int maxGapDays, int kmTolerance, double pricePct) {
        RepostRateProjection result =
                repository.measureRepostRate(windowDays, maxGapDays, kmTolerance, pricePct);

        long soldRows = value(result.getSoldRows());
        long specMatched = value(result.getSpecMatched());
        long dealerMatched = value(result.getDealerMatched());

        return new RepostRateView(
                windowDays,
                soldRows,
                specMatched,
                dealerMatched,
                pct(specMatched, soldRows),
                pct(dealerMatched, soldRows)
        );
    }

    private static long value(Long count) {
        return count == null ? 0L : count;
    }

    private static int pct(long part, long whole) {
        return whole == 0 ? 0 : Math.round(part * 100f / whole);
    }
}
