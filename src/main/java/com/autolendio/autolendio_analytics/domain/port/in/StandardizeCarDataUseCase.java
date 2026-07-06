package com.autolendio.autolendio_analytics.domain.port.in;

public interface StandardizeCarDataUseCase {
    void standardizeAllWheelDrive();
    void standardizeMakeCasing();
    void standardizeModelCasing();
}
