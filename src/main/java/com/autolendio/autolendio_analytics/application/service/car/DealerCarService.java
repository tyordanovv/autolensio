package com.autolendio.autolendio_analytics.application.service.car;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerCarWithDealerView;
import com.autolendio.autolendio_analytics.application.dto.dealer.SaveDealerCarCommand;
import com.autolendio.autolendio_analytics.domain.model.car.DealerCar;
import com.autolendio.autolendio_analytics.domain.model.car.DealerCarStatus;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.in.car.DealerCarUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.car.DealerCarCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.DealerCarQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import com.autolendio.autolendio_analytics.infrastructure.exception.UnauthorizedAccessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DealerCarService implements DealerCarUseCase {

    private final DealerCarQueryPort queryPort;
    private final DealerCarCommandPort commandPort;
    private final UserQueryPort userQueryPort;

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

    public List<DealerCarWithDealerView> getAllCarsWithDealer() {
        log.debug("Fetching all dealer cars with dealer identity (admin)");

        List<DealerCar> cars = queryPort.findAll();
        if (cars.isEmpty()) {
            return List.of();
        }

        Map<String, User> dealersById = userQueryPort.findAll().stream()
                .collect(Collectors.toMap(user -> user.getId().value(), Function.identity()));

        return cars.stream()
                .map(car -> DealerCarWithDealerView.of(car, dealersById.get(car.getUserId())))
                .toList();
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
                command.purchasePrice(),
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
                command.purchasePrice(),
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
