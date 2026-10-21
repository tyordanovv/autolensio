package com.autolendio.autolendio_analytics.domain.port.in.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.GovIngestStatusView;

import java.time.YearMonth;

public interface GovDataIngestUseCase {

    /**
     * Ingests every МВР snapshot newer than the latest one already ingested (only the newest one when nothing
     * is ingested yet), synchronously. A no-op while another run holds the ingest lock.
     */
    GovIngestStatusView ingestNew(String trigger);

    /**
     * Starts ingesting, in the background, every snapshot from {@code from} on that is not ingested yet.
     *
     * @throws IllegalStateException when a run is already in progress
     */
    GovIngestStatusView startBackfill(YearMonth from);

    GovIngestStatusView status();

    /** Re-downloads the Eurostat fleet series. Failure-isolated: errors are logged, never thrown. */
    void refreshEurostat();
}
