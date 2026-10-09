package com.autolendio.autolendio_analytics.domain.port.out.transport;

import com.autolendio.autolendio_analytics.domain.model.transport.TransportTrip;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TransportTripQueryPort {

    Optional<TransportTrip> findById(Long id);

    /** Every trip a carrier has posted, soonest departure first, regardless of free spots. */
    List<TransportTrip> findByCarrierId(String carrierId);

    /**
     * Candidate trips for a dealer search: departing on or after {@code after}, each loaded
     * with its full stop list. Route matching (which country sits before which) is done in
     * Java by the caller via {@link TransportTrip#matchesRoute} rather than in SQL — trip
     * volume is tiny at this stage, and a plain in-memory scan keeps the matching rule a single,
     * unit-testable piece of logic instead of a self-join that has to stay in sync with it.
     * Callers still filter on {@code freeSpots > 0} themselves since this returns every trip in
     * the date window.
     */
    List<TransportTrip> findDepartingOnOrAfter(LocalDate after);
}
