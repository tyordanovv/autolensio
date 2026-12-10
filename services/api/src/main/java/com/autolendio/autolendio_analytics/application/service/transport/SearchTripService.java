package com.autolendio.autolendio_analytics.application.service.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.TripContactView;
import com.autolendio.autolendio_analytics.application.dto.transport.TripSearchQuery;
import com.autolendio.autolendio_analytics.application.dto.transport.TripView;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportTrip;
import com.autolendio.autolendio_analytics.domain.port.in.transport.SearchTripUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportContactRevealPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportTripQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** The dealer-facing side of transport: searching carrier trips and revealing a contact. */
@Service
@RequiredArgsConstructor
@Slf4j
public class SearchTripService implements SearchTripUseCase {

    private final TransportTripQueryPort queryPort;
    private final TransportContactRevealPort contactRevealPort;
    private final UserQueryPort userQueryPort;

    @Override
    public List<TripView> searchTrips(TripSearchQuery query) {
        LocalDate after = query.after() != null ? query.after() : LocalDate.now();
        log.debug("Searching transport trips: from={}, to={}, after={}", query.fromCountry(), query.toCountry(), after);

        List<TransportTrip> matches = queryPort.findDepartingOnOrAfter(after).stream()
                .filter(trip -> trip.isSearchable(after))
                .filter(trip -> trip.matchesRoute(query.fromCountry(), query.toCountry()))
                .sorted(Comparator.comparing(TransportTrip::getDepartureDate))
                .toList();

        if (matches.isEmpty()) {
            return List.of();
        }

        // One batched lookup for every distinct carrier in the result, not one per trip —
        // same shape as CrmNoteService resolving note authors.
        Map<String, User> carriers = userQueryPort.findByIds(
                        matches.stream().map(TransportTrip::getCarrierId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(u -> u.getId().value(), Function.identity()));

        return matches.stream()
                .map(trip -> ManageTripService.toView(trip, carriers.get(trip.getCarrierId()), null, false))
                .toList();
    }

    @Transactional
    @Override
    public TripContactView revealContact(Long tripId, String dealerId) {
        TransportTrip trip = queryPort.findById(tripId)
                .orElseThrow(() -> new NotFoundException("Trip not found: " + tripId));

        User carrier = userQueryPort.findById(trip.getCarrierId())
                .orElseThrow(() -> new NotFoundException("Carrier not found for trip: " + tripId));

        contactRevealPort.record(tripId, dealerId);

        log.info("Dealer '{}' revealed contact for trip {} (carrier '{}')", dealerId, tripId, trip.getCarrierId());

        return new TripContactView(carrier.getCompanyName(), carrier.getPhone(), carrier.getEmail().value());
    }
}
