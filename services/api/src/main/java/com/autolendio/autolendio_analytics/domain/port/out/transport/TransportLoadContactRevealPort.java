package com.autolendio.autolendio_analytics.domain.port.out.transport;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Carriers revealing a dealer's contact on a load: the mirror of {@link TransportContactRevealPort}. */
public interface TransportLoadContactRevealPort {

    void record(Long loadId, String carrierId);

    /** Batched so a dealer's load list stays one extra query, not one per load. */
    Map<Long, Long> countByLoadIds(Collection<Long> loadIds);

    default long countByLoadId(Long loadId) {
        return countByLoadIds(List.of(loadId)).getOrDefault(loadId, 0L);
    }
}
