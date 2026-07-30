package com.autolendio.autolendio_analytics.domain.port.out.car;

public interface CarOfferStandardizationPort {
    int standardizeAllWheelDrive(int batchSize);
    int standardizeMakeCasing(int batchSize);
    int standardizeModelCasing(int batchSize);
}
