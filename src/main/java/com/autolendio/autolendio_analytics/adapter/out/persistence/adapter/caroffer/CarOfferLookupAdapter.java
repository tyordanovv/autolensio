package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.caroffer;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarOfferLookupPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;

@Component
@RequiredArgsConstructor
public class CarOfferLookupAdapter implements CarOfferLookupPort {

    private final CarOfferAnalyticsRepository repository;

    @Override
    public List<CarOfferRef> findByPlatformIds(Collection<String> platformIds) {
        if (platformIds == null || platformIds.isEmpty()) {
            return List.of();
        }

        return repository.findByPlatformIdIn(platformIds).stream()
                .map(entity -> new CarOfferRef(
                        entity.getId(), entity.getPlatformId(), Boolean.TRUE.equals(entity.getIsForSale())))
                .toList();
    }
}
