package com.autolendio.autolendio_analytics.application.service.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.LoadContactView;
import com.autolendio.autolendio_analytics.application.dto.transport.LoadView;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportLoad;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportTrip;
import com.autolendio.autolendio_analytics.domain.port.in.transport.FindLoadsUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportLoadContactRevealPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportLoadQueryPort;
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

/**
 * Loads as a carrier sees them. The board is route-first: {@link #loadsOnMyRoutes} lists only the
 * loads that fit one of the carrier's own upcoming trips, and that is what the app counts and
 * leads with. {@link #allOpenLoads} lists every open load, each marked with the trips it fits, so
 * a carrier can also plan a separate trip for one that is off their routes.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CarrierLoadService implements FindLoadsUseCase {

    private final TransportLoadQueryPort loadQueryPort;
    private final TransportTripQueryPort tripQueryPort;
    private final TransportLoadContactRevealPort contactRevealPort;
    private final UserQueryPort userQueryPort;

    @Override
    public List<LoadView> loadsOnMyRoutes(String carrierId) {
        return loads(carrierId, true);
    }

    @Override
    public List<LoadView> allOpenLoads(String carrierId) {
        return loads(carrierId, false);
    }

    private List<LoadView> loads(String carrierId, boolean onMyRoutesOnly) {
        LocalDate today = LocalDate.now();

        List<TransportTrip> trips = tripQueryPort.findByCarrierId(carrierId).stream()
                .filter(trip -> trip.isSearchable(today))
                .sorted(Comparator.comparing(TransportTrip::getDepartureDate).thenComparing(TransportTrip::getId))
                .toList();
        if (onMyRoutesOnly && trips.isEmpty()) {
            return List.of();
        }

        record Match(TransportLoad load, List<Long> tripIds) {}
        List<Match> matches = loadQueryPort.findOpenWithPickupOnOrAfter(today).stream()
                .filter(load -> load.isAvailable(today))
                .map(load -> new Match(load, trips.stream().filter(load::fitsTrip).map(TransportTrip::getId).toList()))
                .filter(match -> !onMyRoutesOnly || !match.tripIds().isEmpty())
                .sorted(Comparator.comparing((Match m) -> m.load().getPickupFrom()).thenComparing(m -> m.load().getId()))
                .toList();

        log.debug("Carrier '{}': {} load(s) listed ({}), {} upcoming trip(s)",
                carrierId, matches.size(), onMyRoutesOnly ? "on their routes" : "all open", trips.size());
        if (matches.isEmpty()) {
            return List.of();
        }

        // One batched lookup for every dealer in the result, as SearchTripService does for carriers.
        Map<String, User> dealers = userQueryPort.findByIds(
                        matches.stream().map(m -> m.load().getDealerId()).distinct().toList())
                .stream()
                .collect(Collectors.toMap(u -> u.getId().value(), Function.identity()));

        return matches.stream()
                .map(m -> ManageLoadService.toView(m.load(), dealers.get(m.load().getDealerId()), null, m.tripIds()))
                .toList();
    }

    @Transactional
    @Override
    public LoadContactView revealContact(Long loadId, String carrierId) {
        TransportLoad load = loadQueryPort.findById(loadId)
                .filter(TransportLoad::isOpen)
                .orElseThrow(() -> new NotFoundException("Load not found: " + loadId));

        User dealer = userQueryPort.findById(load.getDealerId())
                .orElseThrow(() -> new NotFoundException("Dealer not found for load: " + loadId));

        contactRevealPort.record(loadId, carrierId);

        log.info("Carrier '{}' revealed contact for load {} (dealer '{}')", carrierId, loadId, load.getDealerId());

        return new LoadContactView(
                ManageLoadService.dealerName(dealer),
                ManageLoadService.personName(dealer),
                dealer.getPhone(),
                dealer.getEmail().value());
    }
}
