package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerMarketCensusView;
import com.autolendio.autolendio_analytics.domain.port.in.admin.DealerMarketCensusUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.admin.DealerMarketCensusQueryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * "How many dealers are in the data, how big are they, and which of them are already ours."
 *
 * <p>Answers two questions the product has been guessing at: whether {@code dealer_url} coverage
 * is good enough to build per-dealer features on, and how large the addressable dealer market
 * actually is next to the handful of registered accounts.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DealerMarketCensusService implements DealerMarketCensusUseCase {

    private static final int MAX_DEALERS = 500;

    private final DealerMarketCensusQueryPort censusQueryPort;

    @Override
    public DealerMarketCensusView census(int dealerLimit) {
        int limit = Math.clamp(dealerLimit, 1, MAX_DEALERS);

        DealerMarketCensusView census = censusQueryPort.census(limit);

        log.info("Dealer market census: {} storefronts ({} registered), dealer identity on {}% of offers",
                census.distinctDealers(), census.registeredDealers(), census.dealerCoveragePct());

        return census;
    }
}
