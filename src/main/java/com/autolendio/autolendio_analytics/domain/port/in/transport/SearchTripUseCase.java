package com.autolendio.autolendio_analytics.domain.port.in.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.TripContactView;
import com.autolendio.autolendio_analytics.application.dto.transport.TripSearchQuery;
import com.autolendio.autolendio_analytics.application.dto.transport.TripView;

import java.util.List;

/** The dealer-facing side of transport: searching trips and revealing a carrier's contact. */
public interface SearchTripUseCase {

    /** Matching trips (see TransportTrip.matchesRoute), soonest departure first. */
    List<TripView> searchTrips(TripSearchQuery query);

    /**
     * Reveals the carrier's phone/email for one trip, and records that this dealer did so —
     * the demand signal the feature is measured by. Idempotent in effect (revealing twice just
     * records twice), never destructive.
     */
    TripContactView revealContact(Long tripId, String dealerId);
}
