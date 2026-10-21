package com.autolendio.autolendio_analytics.domain.port.in.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.MarketDepthView;
import com.autolendio.autolendio_analytics.application.dto.govdata.MarketSignalsView;

/** Dealer-facing reads over the latest market-signal run. */
public interface MarketSignalsUseCase {

    /** The "Пазарни сигнали" screen. */
    MarketSignalsView signals();

    /** Supply cover for every model, for dashboard rows and model pages. */
    MarketDepthView depth();
}
