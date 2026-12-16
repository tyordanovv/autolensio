package com.autolendio.autolendio_analytics.domain.port.in.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.LoadContactView;
import com.autolendio.autolendio_analytics.application.dto.transport.LoadView;

import java.util.List;

/** The carrier-facing side of loads: what dealers want moved along the carrier's own trips. */
public interface FindLoadsUseCase {

    /**
     * Open loads that fit at least one of the carrier's upcoming trips with a free spot
     * ({@code TransportLoad.fitsTrip}), each with the ids of the trips it fits, soonest pickup
     * first. Empty when the carrier has no such trip.
     */
    List<LoadView> loadsOnMyRoutes(String carrierId);

    /**
     * Every open load whose pickup window is not over, soonest pickup first, each with the ids of
     * the carrier's trips it fits (empty when none does): the carrier app's "Всички" tab, where a
     * load off the carrier's routes can still be worth a separate trip.
     */
    List<LoadView> allOpenLoads(String carrierId);

    /**
     * Reveals the dealer's phone and email for an open load and records that this carrier did
     * so. Revealing twice records twice; a closed or unknown load is a 404.
     */
    LoadContactView revealContact(Long loadId, String carrierId);
}
