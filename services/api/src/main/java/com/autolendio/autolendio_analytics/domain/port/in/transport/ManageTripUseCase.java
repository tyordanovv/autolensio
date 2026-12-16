package com.autolendio.autolendio_analytics.domain.port.in.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.SaveTripCommand;
import com.autolendio.autolendio_analytics.application.dto.transport.TripView;

import java.util.List;

/** A carrier's own trips — "Моите курсове". Nothing here is reachable by a dealer account. */
public interface ManageTripUseCase {

    /** Soonest departure first, every trip regardless of whether it still has free spots. */
    List<TripView> listMyTrips(String carrierId);

    TripView createTrip(SaveTripCommand command);

    TripView updateTrip(Long tripId, SaveTripCommand command);

    void deleteTrip(Long tripId, String carrierId);

    TripView updateFreeSpots(Long tripId, String carrierId, int freeSpots);

    /** Pauses ({@code false}) or resumes a trip; every other detail stays as it was. */
    TripView setActive(Long tripId, String carrierId, boolean active);
}
