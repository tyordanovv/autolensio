package com.autolendio.autolendio_analytics.application.service.car;

import com.autolendio.autolendio_analytics.domain.port.in.car.StandardizeCarDataUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarOfferStandardizationPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class CarDataStandardizationService implements StandardizeCarDataUseCase {

    static final int BATCH_SIZE = 500;

    private final CarOfferStandardizationPort standardizationPort;

    @Override
    public void standardizeAllWheelDrive() {
        log.info("Starting all_wheel_drive standardization");
        int totalUpdated = 0;
        int updatedInBatch;
        do {
            updatedInBatch = standardizationPort.standardizeAllWheelDrive(BATCH_SIZE);
            totalUpdated += updatedInBatch;
        } while (updatedInBatch == BATCH_SIZE);
        log.info("Finished all_wheel_drive standardization, {} car offers updated", totalUpdated);
    }

    @Override
    public void standardizeMakeCasing() {
        log.info("Starting make casing standardization");
        int totalUpdated = 0;
        int updatedInBatch;
        do {
            updatedInBatch = standardizationPort.standardizeMakeCasing(BATCH_SIZE);
            totalUpdated += updatedInBatch;
        } while (updatedInBatch == BATCH_SIZE);
        log.info("Finished make casing standardization, {} car offers updated", totalUpdated);
    }

    @Override
    public void standardizeModelCasing() {
        log.info("Starting model casing standardization");
        int totalUpdated = 0;
        int updatedInBatch;
        do {
            updatedInBatch = standardizationPort.standardizeModelCasing(BATCH_SIZE);
            totalUpdated += updatedInBatch;
        } while (updatedInBatch == BATCH_SIZE);
        log.info("Finished model casing standardization, {} car offers updated", totalUpdated);
    }
}
