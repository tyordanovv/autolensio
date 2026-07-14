package com.autolendio.autolendio_analytics.application.service.car;

import com.autolendio.autolendio_analytics.application.dto.dealer.SaveDealerCarCommand;
import com.autolendio.autolendio_analytics.domain.model.DealerCar;
import com.autolendio.autolendio_analytics.domain.model.DealerCarStatus;
import com.autolendio.autolendio_analytics.domain.port.in.DealerCarUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.DealerCarCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.DealerCarQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import com.autolendio.autolendio_analytics.infrastructure.exception.UnauthorizedAccessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class DealerCarService implements DealerCarUseCase {

    private final DealerCarQueryPort queryPort;
    private final DealerCarCommandPort commandPort;

    @Transactional
    public DealerCar save(SaveDealerCarCommand command) {
        if (command.id() == null) {
            return create(command);
        }
        return update(command);
    }

    public List<DealerCar> getMyCars(String userId) {
        log.debug("Fetching dealer cars for user '{}'", userId);
        return queryPort.findByUserId(userId);
    }

    public List<DealerCar> getAllCars() {
        log.debug("Fetching all dealer cars (admin)");
        return queryPort.findAll();
    }

    private DealerCar create(SaveDealerCarCommand command) {
        DealerCar car = DealerCar.create(
                command.userId(),
                command.make(),
                command.model(),
                command.generation(),
                command.year(),
                command.km(),
                command.ps(),
                command.fuelType(),
                command.gearbox(),
                command.engineSize(),
                command.color(),
                command.awd(),
                command.price(),
                command.publishedAt(),
                command.soldAt()
        );
        return commandPort.save(car);
    }

    private DealerCar update(SaveDealerCarCommand command) {
        DealerCar existing = loadOwned(command.id(), command.userId());

        DealerCarStatus newStatus = (command.status() != null)
                ? DealerCarStatus.valueOf(command.status())
                : existing.getStatus();

        DealerCar updated = existing.update(
                command.make(),
                command.model(),
                command.generation(),
                command.year(),
                command.km(),
                command.ps(),
                command.fuelType(),
                command.gearbox(),
                command.engineSize(),
                command.color(),
                command.awd(),
                command.price(),
                newStatus,
                command.publishedAt(),
                command.soldAt()
        );
        return commandPort.save(updated);
    }

    private DealerCar loadOwned(Long id, String userId) {
        DealerCar car = queryPort.findById(id)
                .orElseThrow(() -> new NotFoundException("Dealer car not found: " + id));

        if (!car.getUserId().equals(userId)) {
            throw new UnauthorizedAccessException("User not authorized for dealer car: " + id);
        }

        return car;
    }
}
