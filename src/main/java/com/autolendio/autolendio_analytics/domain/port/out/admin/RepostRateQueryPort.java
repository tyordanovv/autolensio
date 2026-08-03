package com.autolendio.autolendio_analytics.domain.port.out.admin;

import com.autolendio.autolendio_analytics.application.dto.dealer.RepostRateView;

public interface RepostRateQueryPort {

    RepostRateView measure(int windowDays, int maxGapDays, int kmTolerance, double pricePct);
}
