package com.autolendio.autolendio_analytics.domain.port.in.admin;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerMarketCensusView;

public interface DealerMarketCensusUseCase {

    /** @param dealerLimit how many storefronts to return, largest live inventory first. */
    DealerMarketCensusView census(int dealerLimit);
}
