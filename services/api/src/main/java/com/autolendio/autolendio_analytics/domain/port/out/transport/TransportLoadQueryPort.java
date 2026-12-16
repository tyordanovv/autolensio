package com.autolendio.autolendio_analytics.domain.port.out.transport;

import com.autolendio.autolendio_analytics.domain.model.transport.TransportLoad;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TransportLoadQueryPort {

    Optional<TransportLoad> findById(Long id);

    /** Every load a dealer has posted, open and closed. */
    List<TransportLoad> findByDealerId(String dealerId);

    /**
     * Candidates for a carrier: open loads whose pickup window ends on or after {@code today}.
     * Which of them fit the carrier's trips is decided in Java by {@link TransportLoad#fitsTrip},
     * the same "narrow by date in SQL, match in Java" split as {@link TransportTripQueryPort}.
     */
    List<TransportLoad> findOpenWithPickupOnOrAfter(LocalDate today);
}
