package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.caroffer;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarOfferStandardizationPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class CarOfferStandardizationAdapter implements CarOfferStandardizationPort {

    private final CarOfferAnalyticsRepository repository;

    @Override
    @Transactional
    public int extractListingFlags(int batchSize) {
        return repository.extractListingFlagsBatch(batchSize);
    }

    @Override
    @Transactional
    public int standardizeMakeCasing(int batchSize) {
        return repository.standardizeMakeCasingBatch(batchSize);
    }

    @Override
    @Transactional
    public int standardizeModelCasing(int batchSize) {
        return repository.standardizeModelCasingBatch(batchSize);
    }
}
