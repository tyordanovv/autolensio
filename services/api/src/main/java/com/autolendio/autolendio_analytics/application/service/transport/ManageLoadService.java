package com.autolendio.autolendio_analytics.application.service.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.LoadView;
import com.autolendio.autolendio_analytics.application.dto.transport.SaveLoadCommand;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportLoad;
import com.autolendio.autolendio_analytics.domain.port.in.transport.ManageLoadUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportLoadCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportLoadContactRevealPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportLoadQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * A dealer's own loads. Same ownership-checked CRUD shape as {@link ManageTripService}: every
 * write loads the load first and confirms it belongs to the calling dealer.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ManageLoadService implements ManageLoadUseCase {

    private static final Comparator<TransportLoad> OPEN_FIRST = Comparator
            .comparing((TransportLoad load) -> !load.isOpen())
            .thenComparing(load -> load.isOpen() ? load.getPickupFrom().toEpochDay() : -load.getClosedAt().getEpochSecond())
            .thenComparing(TransportLoad::getId);

    private final TransportLoadQueryPort queryPort;
    private final TransportLoadCommandPort commandPort;
    private final TransportLoadContactRevealPort contactRevealPort;
    private final UserQueryPort userQueryPort;

    @Override
    public List<LoadView> listMyLoads(String dealerId) {
        log.debug("Listing loads for dealer '{}'", dealerId);

        List<TransportLoad> loads = queryPort.findByDealerId(dealerId).stream().sorted(OPEN_FIRST).toList();
        Map<Long, Long> reveals = contactRevealPort.countByLoadIds(loads.stream().map(TransportLoad::getId).toList());
        User dealer = userQueryPort.findById(dealerId).orElse(null);

        return loads.stream()
                .map(load -> toView(load, dealer, reveals.getOrDefault(load.getId(), 0L), null))
                .toList();
    }

    @Transactional
    @Override
    public LoadView createLoad(SaveLoadCommand command) {
        TransportLoad saved = commandPort.save(TransportLoad.create(command.dealerId(), toDetails(command)));

        log.info("Dealer '{}' posted load {} ({} → {}, {} car(s), pickup {}..{})",
                command.dealerId(), saved.getId(), saved.getFromCountry(), saved.getToCountry(),
                saved.getCarCount(), saved.getPickupFrom(), saved.getPickupTo());

        return toView(saved, userQueryPort.findById(command.dealerId()).orElse(null), 0L, null);
    }

    @Transactional
    @Override
    public LoadView updateLoad(Long loadId, SaveLoadCommand command) {
        TransportLoad saved = commandPort.save(loadOwned(loadId, command.dealerId()).edit(toDetails(command)));

        log.info("Dealer '{}' updated load {}", command.dealerId(), loadId);

        return toView(saved, userQueryPort.findById(command.dealerId()).orElse(null),
                contactRevealPort.countByLoadId(loadId), null);
    }

    @Transactional
    @Override
    public LoadView closeLoad(Long loadId, String dealerId) {
        TransportLoad saved = commandPort.save(loadOwned(loadId, dealerId).close());

        log.info("Dealer '{}' closed load {}", dealerId, loadId);

        return toView(saved, userQueryPort.findById(dealerId).orElse(null), contactRevealPort.countByLoadId(loadId), null);
    }

    @Transactional
    @Override
    public void deleteLoad(Long loadId, String dealerId) {
        loadOwned(loadId, dealerId);
        commandPort.deleteById(loadId);

        log.info("Dealer '{}' deleted load {}", dealerId, loadId);
    }

    /**
     * Another dealer's load answers exactly like a missing one (404): ids are sequential, so a
     * different answer would tell a dealer which ids exist. Not UnauthorizedAccessException, which
     * GlobalExceptionHandler does not map (it would surface as a 500).
     */
    private TransportLoad loadOwned(Long loadId, String dealerId) {
        return queryPort.findById(loadId)
                .filter(load -> load.getDealerId().equals(dealerId))
                .orElseThrow(() -> new NotFoundException("Load not found: " + loadId));
    }

    private static TransportLoad.Details toDetails(SaveLoadCommand c) {
        // Null stays null so the domain answers "needs at least one car" (a 400), not an NPE here.
        List<TransportLoad.LoadCar> cars = c.cars() == null ? null : c.cars().stream()
                .map(car -> car == null ? null : new TransportLoad.LoadCar(car.description(), car.year(), car.count(), car.drivable()))
                .toList();
        return new TransportLoad.Details(c.fromCountry(), c.fromCity(), c.toCountry(), c.toCity(),
                c.pickupFrom(), c.pickupTo(), cars, c.pricePerCar());
    }

    /** The dealership's name as carriers see it; a dealer who never filled it in shows their own name. */
    static String dealerName(User dealer) {
        if (dealer == null) {
            return null;
        }
        if (dealer.getDealershipName() != null && !dealer.getDealershipName().isBlank()) {
            return dealer.getDealershipName().trim();
        }
        return personName(dealer);
    }

    static String personName(User user) {
        String name = String.join(" ",
                user.getFirstName() == null ? "" : user.getFirstName().trim(),
                user.getLastName() == null ? "" : user.getLastName().trim()).trim();
        return name.isEmpty() ? null : name;
    }

    static LoadView toView(TransportLoad load, User dealer, Long contactRevealCount, List<Long> matchingTripIds) {
        Instant closedAt = load.getClosedAt();
        return new LoadView(
                load.getId(),
                dealerName(dealer),
                dealer == null ? null : dealer.getDealershipCity(),
                load.getFromCountry(),
                load.getFromCity(),
                load.getToCountry(),
                load.getToCity(),
                load.getPickupFrom(),
                load.getPickupTo(),
                load.getCars().stream()
                        .map(car -> new LoadView.CarView(car.description(), car.year(), car.count(), car.drivable()))
                        .toList(),
                load.getCarCount(),
                load.getPricePerCar(),
                load.isOpen(),
                closedAt,
                contactRevealCount,
                matchingTripIds,
                load.getCreatedAt(),
                load.getUpdatedAt()
        );
    }
}
