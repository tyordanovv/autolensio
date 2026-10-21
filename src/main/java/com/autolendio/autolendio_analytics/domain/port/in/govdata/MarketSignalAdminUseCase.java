package com.autolendio.autolendio_analytics.domain.port.in.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.MarketSignalRun;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MarketSignalAdminUseCase {

    /**
     * Computes signals as of {@code asOf}. With {@code persist} the run is stored as part of the track record,
     * which fails with {@link IllegalStateException} if a run for that date already exists; without it the result
     * is only returned, which is how a rule change is checked against a fresh snapshot before shipping.
     */
    MarketSignalRun compute(LocalDate asOf, boolean persist, String trigger);

    /**
     * Stores a run for today when none exists for this calendar month yet, or when a newer МВР month has been
     * ingested since the latest run. Empty when nothing was due or there is no МВР data at all.
     */
    Optional<MarketSignalRun> computeIfDue();

    /** Newest first, without model rows. */
    List<MarketSignalRun> history(int limit);
}
