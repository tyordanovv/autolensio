package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.admin;

import java.time.Instant;

/** One make/model/generation a dealer has queried, aggregated over their usage rows. */
public interface DealerSearchProjection {
    String getMake();
    String getModel();
    String getGeneration();
    Long getSearchCount();
    Instant getLastQueriedAt();
}
