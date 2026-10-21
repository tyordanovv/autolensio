package com.autolendio.autolendio_analytics.domain.port.out.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.MarketSignalRun;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** market_signal_runs and market_signals. Runs are append-only. */
public interface MarketSignalPort {

    /** Inserts the run with its model rows; fails if a run for the same as-of date exists. Returns it with its id. */
    MarketSignalRun save(MarketSignalRun run);

    /** The newest run, with its model rows. */
    Optional<MarketSignalRun> findLatest();

    boolean existsForAsOf(LocalDate asOf);

    /** Newest first, without model rows. */
    List<MarketSignalRun> findRecent(int limit);
}
