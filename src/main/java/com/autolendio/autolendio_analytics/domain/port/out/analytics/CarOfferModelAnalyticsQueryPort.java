package com.autolendio.autolendio_analytics.domain.port.out.analytics;

import com.autolendio.autolendio_analytics.application.dto.model.ActiveCarRaw;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import com.autolendio.autolendio_analytics.application.dto.model.SoldCarRaw;

import java.util.List;

public interface CarOfferModelAnalyticsQueryPort {

    List<SoldCarRaw> findSoldOffers(CarOfferFilterQuery filter);

    List<ActiveCarRaw> findActiveOffers(CarOfferFilterQuery filter);
}
