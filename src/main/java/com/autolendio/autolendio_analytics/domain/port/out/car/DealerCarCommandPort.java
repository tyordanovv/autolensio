package com.autolendio.autolendio_analytics.domain.port.out.car;

import com.autolendio.autolendio_analytics.domain.model.car.DealerCar;

public interface DealerCarCommandPort {
    DealerCar save(DealerCar dealerCar);
}
