package com.autolendio.autolendio_analytics.domain.port.in.car;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerCarWithDealerView;
import com.autolendio.autolendio_analytics.application.dto.dealer.SaveDealerCarCommand;
import com.autolendio.autolendio_analytics.domain.model.car.DealerCar;

import java.util.List;

public interface DealerCarUseCase {
    DealerCar save(SaveDealerCarCommand command);
    List<DealerCar> getMyCars(String userId);
    List<DealerCarWithDealerView> getAllCarsWithDealer();
}
