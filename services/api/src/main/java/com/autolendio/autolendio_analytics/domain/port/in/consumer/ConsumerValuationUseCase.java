package com.autolendio.autolendio_analytics.domain.port.in.consumer;

import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerValuationCommand;

public interface ConsumerValuationUseCase {

    /**
     * Records a seller lead and emails a valuation report for the described car.
     * Repeat requests inside the cooldown update the lead but skip the email.
     */
    void requestSellValuation(ConsumerValuationCommand command);

    /**
     * Records a buyer lead and emails a fair-price report for the described car.
     * Same cooldown semantics as the sell flow; the (email, BUY) lead is tracked
     * independently of any (email, SELL) lead.
     */
    void requestBuyValuation(ConsumerValuationCommand command);
}
