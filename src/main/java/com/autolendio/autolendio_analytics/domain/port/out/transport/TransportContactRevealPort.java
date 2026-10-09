package com.autolendio.autolendio_analytics.domain.port.out.transport;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface TransportContactRevealPort {

    void record(Long tripId, String dealerId);

    /** Batched so a carrier's trip list stays one extra query, not one per trip. */
    Map<Long, Long> countByTripIds(Collection<Long> tripIds);

    /** Convenience single-trip form of {@link #countByTripIds}. */
    default long countByTripId(Long tripId) {
        return countByTripIds(List.of(tripId)).getOrDefault(tripId, 0L);
    }
}
