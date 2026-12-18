package com.autolendio.autolendio_analytics.domain.port.in.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.TripContactView;
import com.autolendio.autolendio_analytics.application.dto.transport.TripSearchQuery;
import com.autolendio.autolendio_analytics.application.dto.transport.TripView;

import java.util.List;

/** The dealer-facing side of transport: finding carriers' trips and revealing a carrier's contact. */
public interface SearchTripUseCase {

    /** Matching trips (see TransportTrip.matchesRoute; a null country is any), soonest departure first. */
    List<TripView> searchTrips(TripSearchQuery query);

    /**
     * The trips that can carry one of the dealer's own loads ({@code TransportLoad.fittingTrips},
     * the rule carriers' lists use), soonest first; none once the load is closed or its pickup days
     * are over. Another dealer's load answers like a missing one (404).
     */
    List<TripView> tripsForLoad(Long loadId, String dealerId);

    /**
     * Reveals the carrier's phone/email for one trip, and records that this dealer did so —
     * the demand signal the feature is measured by. Idempotent in effect (revealing twice just
     * records twice), never destructive. Only for a trip still on the board: a paused, full or
     * departed one answers like a missing one (404).
     */
    TripContactView revealContact(Long tripId, String dealerId);
}
