package com.autolendio.autolendio_analytics.domain.port.in;

import com.autolendio.autolendio_analytics.application.dto.consumer.SellValuationCommand;

public interface RequestSellValuationUseCase {

    /**
     * Records the consumer lead and emails a market valuation report for the
     * described car. Repeat requests inside the cooldown update the lead but
     * skip the email.
     */
    void requestSellValuation(SellValuationCommand command);
}
