package com.autolendio.autolendio_analytics.domain.port.out;

public interface CarOfferStandardizationPort {
    int standardizeAllWheelDrive(int batchSize);
    int standardizeMakeCasing(int batchSize);
    int standardizeModelCasing(int batchSize);
}
