package com.autolendio.autolendio_analytics.domain.port.in.admin;

import com.autolendio.autolendio_analytics.application.dto.dealer.RepostRateView;

public interface DataQualityUseCase {

    /** @param windowDays trailing sold-side window to measure over. */
    RepostRateView repostRate(int windowDays);
}
