package com.autolendio.autolendio_analytics.domain.port.out;

import com.autolendio.autolendio_analytics.domain.model.DealerCar;

public interface DealerCarCommandPort {
    DealerCar save(DealerCar dealerCar);
}
