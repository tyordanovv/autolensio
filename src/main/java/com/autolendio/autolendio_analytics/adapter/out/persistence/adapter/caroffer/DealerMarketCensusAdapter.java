package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.caroffer;

import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dealer.DealerMarketCoverageProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerMarketCensusView;
import com.autolendio.autolendio_analytics.domain.port.out.admin.DealerMarketCensusQueryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class DealerMarketCensusAdapter implements DealerMarketCensusQueryPort {

    private final CarOfferAnalyticsRepository repository;

    @Override
    public DealerMarketCensusView census(int dealerLimit) {
        DealerMarketCoverageProjection coverage = repository.findDealerMarketCoverage();

        long totalOffers = value(coverage.getTotalOffers());
        long activeOffers = value(coverage.getActiveOffers());
        long offersWithDealer = value(coverage.getOffersWithDealer());
        long activeOffersWithDealer = value(coverage.getActiveOffersWithDealer());

        List<DealerMarketCensusView.DealerMarketRow> dealers =
                repository.findDealerMarketRows(dealerLimit).stream()
                        .map(row -> new DealerMarketCensusView.DealerMarketRow(
                                row.getDealerUrl(),
                                row.getDealerName(),
                                row.getDealerLocation(),
                                value(row.getActiveOffers()),
                                value(row.getSoldLast90d()),
                                Boolean.TRUE.equals(row.getRegistered())
                        ))
                        .toList();

        return new DealerMarketCensusView(
                totalOffers,
                activeOffers,
                offersWithDealer,
                activeOffersWithDealer,
                pct(offersWithDealer, totalOffers),
                pct(activeOffersWithDealer, activeOffers),
                value(coverage.getDistinctDealers()),
                value(coverage.getRegisteredDealers()),
                dealers
        );
    }

    private static long value(Long count) {
        return count == null ? 0L : count;
    }

    /** Whole percent; an empty market reports 0 rather than dividing by zero. */
    private static int pct(long part, long whole) {
        return whole == 0 ? 0 : Math.round(part * 100f / whole);
    }
}
