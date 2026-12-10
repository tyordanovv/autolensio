package com.autolendio.autolendio_analytics.domain.port.in.car;

public interface StandardizeCarDataUseCase {
    void standardizeAllWheelDrive();
    void standardizeMakeCasing();
    void standardizeModelCasing();
}
