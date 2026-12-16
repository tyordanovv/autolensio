package com.autolendio.autolendio_analytics.application.service.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.SaveTripCommand;
import com.autolendio.autolendio_analytics.application.dto.transport.TripView;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportTrip;
import com.autolendio.autolendio_analytics.domain.port.in.transport.ManageTripUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportContactRevealPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportTripCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportTripQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import com.autolendio.autolendio_analytics.infrastructure.exception.UnauthorizedAccessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * A carrier's own trips. Mirrors {@code DealerCarService}'s ownership-checked CRUD shape:
 * every write loads the trip first and confirms it belongs to the calling carrier.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ManageTripService implements ManageTripUseCase {

    private final TransportTripQueryPort queryPort;
    private final TransportTripCommandPort commandPort;
    private final TransportContactRevealPort contactRevealPort;
    private final UserQueryPort userQueryPort;

    @Override
    public List<TripView> listMyTrips(String carrierId) {
        log.debug("Listing trips for carrier '{}'", carrierId);

        List<TransportTrip> trips = queryPort.findByCarrierId(carrierId).stream()
                .sorted(java.util.Comparator.comparing(TransportTrip::getDepartureDate))
                .toList();

        Map<Long, Long> revealCounts = contactRevealPort.countByTripIds(trips.stream().map(TransportTrip::getId).toList());

        User carrier = userQueryPort.findById(carrierId).orElse(null);
        return trips.stream().map(trip -> toView(trip, carrier, revealCounts.get(trip.getId()), false)).toList();
    }

    @Transactional
    @Override
    public TripView createTrip(SaveTripCommand command) {
        TransportTrip saved = commandPort.save(TransportTrip.create(
                command.carrierId(), toStops(command.stops()), command.departureDate(),
                command.freeSpots(), command.capacity(), command.pricePerCar()));

        log.info("Carrier '{}' created trip {} ({} stops, departs {})",
                command.carrierId(), saved.getId(), saved.getStops().size(), saved.getDepartureDate());

        return toView(saved, userQueryPort.findById(command.carrierId()).orElse(null), 0L, false);
    }

    @Transactional
    @Override
    public TripView updateTrip(Long tripId, SaveTripCommand command) {
        TransportTrip existing = loadOwned(tripId, command.carrierId());

        TransportTrip saved = commandPort.save(existing.edit(
                toStops(command.stops()), command.departureDate(), command.freeSpots(), command.capacity(),
                command.pricePerCar()));

        log.info("Carrier '{}' updated trip {}", command.carrierId(), tripId);

        return toView(saved, userQueryPort.findById(command.carrierId()).orElse(null),
                contactRevealPort.countByTripId(tripId), false);
    }

    @Transactional
    @Override
    public void deleteTrip(Long tripId, String carrierId) {
        loadOwned(tripId, carrierId);
        commandPort.deleteById(tripId);

        log.info("Carrier '{}' deleted trip {}", carrierId, tripId);
    }

    @Transactional
    @Override
    public TripView updateFreeSpots(Long tripId, String carrierId, int freeSpots) {
        TransportTrip existing = loadOwned(tripId, carrierId);

        TransportTrip saved = commandPort.save(existing.withFreeSpots(freeSpots));

        log.info("Carrier '{}' set trip {} free spots to {}", carrierId, tripId, freeSpots);

        return toView(saved, userQueryPort.findById(carrierId).orElse(null),
                contactRevealPort.countByTripId(tripId), false);
    }

    @Transactional
    @Override
    public TripView setActive(Long tripId, String carrierId, boolean active) {
        TransportTrip saved = commandPort.save(loadOwned(tripId, carrierId).withActive(active));

        log.info("Carrier '{}' {} trip {}", carrierId, active ? "resumed" : "paused", tripId);

        return toView(saved, userQueryPort.findById(carrierId).orElse(null),
                contactRevealPort.countByTripId(tripId), false);
    }

    private TransportTrip loadOwned(Long tripId, String carrierId) {
        TransportTrip trip = queryPort.findById(tripId)
                .orElseThrow(() -> new NotFoundException("Trip not found: " + tripId));

        if (!trip.getCarrierId().equals(carrierId)) {
            throw new UnauthorizedAccessException("Carrier not authorized for trip: " + tripId);
        }

        return trip;
    }

    private List<TransportTrip.TripStop> toStops(List<SaveTripCommand.TripStopInput> stops) {
        return java.util.stream.IntStream.range(0, stops.size())
                .mapToObj(i -> new TransportTrip.TripStop(i, stops.get(i).countryCode(), stops.get(i).city()))
                .toList();
    }

    static TripView toView(TransportTrip trip, User carrier, Long contactRevealCount, boolean includeContact) {
        List<TripView.TripStopView> stops = trip.getStops().stream()
                .map(s -> new TripView.TripStopView(s.position(), s.countryCode(), s.city()))
                .toList();

        return new TripView(
                trip.getId(),
                trip.getCarrierId(),
                carrier == null ? null : carrier.getCompanyName(),
                carrier == null ? null : carrier.getCompanyCity(),
                carrier != null && carrier.isCarrierVerified(),
                includeContact && carrier != null ? carrier.getPhone() : null,
                includeContact && carrier != null ? carrier.getEmail().value() : null,
                stops,
                trip.getDepartureDate(),
                trip.getFreeSpots(),
                trip.getCapacity(),
                trip.isActive(),
                trip.getPricePerCar(),
                contactRevealCount,
                trip.getCreatedAt(),
                trip.getUpdatedAt()
        );
    }
}
