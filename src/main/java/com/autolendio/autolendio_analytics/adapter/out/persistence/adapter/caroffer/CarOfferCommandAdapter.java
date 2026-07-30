package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.caroffer;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarOfferCommandPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;

@Component
@RequiredArgsConstructor
@Slf4j
public class CarOfferCommandAdapter implements CarOfferCommandPort {

    private final CarOfferAnalyticsRepository repository;

    @Override
    @Transactional
    public int stampDealerUrl(String dealerUrl, Collection<String> platformIds) {
        if (dealerUrl == null || platformIds == null || platformIds.isEmpty()) {
            return 0;
        }
        int stamped = repository.stampDealerUrl(dealerUrl, platformIds);
        if (stamped > 0) {
            log.debug("Stamped dealer_url '{}' onto {} car_offers rows", dealerUrl, stamped);
        }
        return stamped;
    }
}
