package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.caroffer;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import com.autolendio.autolendio_analytics.application.dto.model.ActiveCarRaw;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import com.autolendio.autolendio_analytics.application.dto.model.SoldCarRaw;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.CarOfferModelAnalyticsQueryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Cache regions are V2 on purpose: the V1 region cached pre-refactor semantics
 * (no delist window, no lifetime guard) under a collision-prone hashCode() key.
 * The region rename guarantees no pre-refactor entry survives deployment; the
 * canonical {@link CarOfferFilterQuery#cacheKey()} covers every filter field.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CarOfferModelAnalyticsAdapter implements CarOfferModelAnalyticsQueryPort {
    private final CarOfferAnalyticsRepository repository;

    @Override
    @Cacheable(value = "soldRawOffersV2",
            key = "#filter.cacheKey()",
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

    /**
     * {@code daysListed} is computed against {@code CURRENT_DATE} at query time, so a cached
     * entry's ages drift by however long it has been cached. Harmless: the nightly
     * {@code DataStandardizationJob} (03:00) clears both regions, capping the drift at one
     * day against listing ages measured in weeks — and the long-stayer signal ranks a car
     * against this same snapshot, so a uniform one-day offset cancels out of the comparison
     * entirely.
     */
    @Override
    @Cacheable(value = "activeRawOffersV2",
            key = "#filter.cacheKey()",
            unless = "#result == null or #result.isEmpty()")
    public List<ActiveCarRaw> findActiveOffers(CarOfferFilterQuery filter) {
        log.debug("Fetching active offers for filter: {}", filter);
        return repository.findActiveOffers(filter)
                .stream()
                .map(p -> new ActiveCarRaw(
                        p.getEngine(),
                        p.getGearbox(),
                        p.getKm(),
                        p.getLastPrice(),
                        p.getDaysListed()
                ))
                .toList();
    }
}
