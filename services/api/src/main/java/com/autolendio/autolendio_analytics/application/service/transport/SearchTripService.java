package com.autolendio.autolendio_analytics.application.service.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.TripContactView;
import com.autolendio.autolendio_analytics.application.dto.transport.TripSearchQuery;
import com.autolendio.autolendio_analytics.application.dto.transport.TripView;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportLoad;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportTrip;
import com.autolendio.autolendio_analytics.domain.port.in.transport.SearchTripUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportContactRevealPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportLoadQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportTripQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The dealer-facing side of transport: finding carriers' trips (by route, or those that fit one of
 * the dealer's loads) and revealing a carrier's contact.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SearchTripService implements SearchTripUseCase {

    private final TransportTripQueryPort queryPort;
    private final TransportLoadQueryPort loadQueryPort;
    private final TransportContactRevealPort contactRevealPort;
    private final UserQueryPort userQueryPort;

    @Override
    public List<TripView> searchTrips(TripSearchQuery query) {
        LocalDate today = LocalDate.now();
        // A date in the past means "from today": a trip that already left is not on the board.
        LocalDate after = query.after() != null && query.after().isAfter(today) ? query.after() : today;
        log.debug("Searching transport trips: from={}, to={}, after={}", query.fromCountry(), query.toCountry(), after);

        List<TransportTrip> matches = queryPort.findDepartingOnOrAfter(after).stream()
                .filter(trip -> trip.isSearchable(today) && !trip.getDepartureDate().isBefore(after))
                .filter(trip -> trip.matchesRoute(query.fromCountry(), query.toCountry()))
                .sorted(TransportTrip.SOONEST_FIRST)
                .toList();

        return withCarriers(matches);
    }

    @Override
    public List<TripView> tripsForLoad(Long loadId, String dealerId) {
        LocalDate today = LocalDate.now();
        // Another dealer's load answers like a missing one: ids are sequential (ManageLoadService.loadOwned).
        TransportLoad load = loadQueryPort.findById(loadId)
                .filter(l -> l.getDealerId().equals(dealerId))
                .orElseThrow(() -> new NotFoundException("Load not found: " + loadId));

        List<TransportTrip> fitting = load.isAvailable(today)
                ? load.fittingTrips(queryPort.findDepartingOnOrAfter(today), today)
                : List.of();
        log.debug("Dealer '{}': {} trip(s) fit load {}", dealerId, fitting.size(), loadId);

        return withCarriers(fitting);
    }

    @Transactional
    @Override
    public TripContactView revealContact(Long tripId, String dealerId) {
        // Only a trip still on the board: the carrier paused it, filled it or it left, and a dealer
        // who searched before that gets the same answer as for a trip that never existed.
        TransportTrip trip = queryPort.findById(tripId)
                .filter(t -> t.isSearchable(LocalDate.now()))
                .orElseThrow(() -> new NotFoundException("Trip not found: " + tripId));

        User carrier = userQueryPort.findById(trip.getCarrierId())
                .orElseThrow(() -> new NotFoundException("Carrier not found for trip: " + tripId));

        contactRevealPort.record(tripId, dealerId);

        log.info("Dealer '{}' revealed contact for trip {} (carrier '{}')", dealerId, tripId, trip.getCarrierId());

        return new TripContactView(carrier.getCompanyName(), carrier.getPhone(), carrier.getEmail().value());
    }

    /** Resolves every distinct carrier in one batched lookup, not one per trip (as CrmNoteService does for authors). */
    private List<TripView> withCarriers(List<TransportTrip> trips) {
        if (trips.isEmpty()) {
            return List.of();
        }
        Map<String, User> carriers = userQueryPort.findByIds(
                        trips.stream().map(TransportTrip::getCarrierId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(u -> u.getId().value(), Function.identity()));

        return trips.stream()
                .map(trip -> ManageTripService.toView(trip, carriers.get(trip.getCarrierId()), null, false))
                .toList();
    }
}
