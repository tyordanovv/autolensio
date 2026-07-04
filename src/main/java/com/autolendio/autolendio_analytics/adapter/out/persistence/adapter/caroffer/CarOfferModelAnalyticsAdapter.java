package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.caroffer;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import com.autolendio.autolendio_analytics.application.dto.model.SoldCarRaw;
import com.autolendio.autolendio_analytics.domain.port.out.CarOfferModelAnalyticsQueryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class CarOfferModelAnalyticsAdapter implements CarOfferModelAnalyticsQueryPort {
    private final CarOfferAnalyticsRepository repository;

    @Override
    @Cacheable(value = "soldRawOffers",
            key = "#filter.make + ':' + #filter.model + ':' + #filter.hashCode()",
            unless = "#result == null or #result.isEmpty()")
    public List<SoldCarRaw> findSoldOffers(CarOfferFilterQuery filter) {
        log.debug("Fetching sold offers for filter: {}", filter);
        return repository.findSoldOffers(filter)
                .stream()
                .map(p -> new SoldCarRaw(
                        p.getEngine(),
                        p.getGearbox(),
                        p.getKm(),
                        p.getLastPrice(),
                        p.getListingCreatedAt(),
                        p.getSoldDate()
                ))
                .toList();
    }
}
