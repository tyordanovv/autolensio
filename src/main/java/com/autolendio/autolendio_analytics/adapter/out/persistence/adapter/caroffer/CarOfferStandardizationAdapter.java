package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.caroffer;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.CarOfferEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import com.autolendio.autolendio_analytics.domain.port.out.CarOfferStandardizationPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class CarOfferStandardizationAdapter implements CarOfferStandardizationPort {

    private static final String ALL_WHEEL_DRIVE_KEYWORD = "4x4";

    private final CarOfferAnalyticsRepository repository;

    @Override
    @Transactional
    public int standardizeAllWheelDrive(int batchSize) {
        List<CarOfferEntity> batch = repository.findByAllWheelDriveIsNull(PageRequest.of(0, batchSize)).getContent();
        if (batch.isEmpty()) {
            return 0;
        }

        batch.forEach(entity -> entity.setAllWheelDrive(hasAllWheelDrive(entity.getCarExtras())));
        repository.saveAll(batch);
        return batch.size();
    }

    private boolean hasAllWheelDrive(Map<String, Object> carExtras) {
        if (carExtras == null || carExtras.isEmpty()) {
            return false;
        }
        return carExtras.values().stream()
                .filter(Collection.class::isInstance)
                .map(Collection.class::cast)
                .flatMap(Collection::stream)
                .anyMatch(value -> ALL_WHEEL_DRIVE_KEYWORD.equalsIgnoreCase(String.valueOf(value)));
    }
}
