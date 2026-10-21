package com.autolendio.autolendio_analytics.adapter.in.batch;

import com.autolendio.autolendio_analytics.domain.port.in.govdata.GovDataIngestUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Daily check for a new МВР snapshot (published on an irregular day early each month, sometimes twice), and
 * a weekly refresh of the Eurostat fleet series. A day with nothing new costs one listing call.
 *
 * <p>Only snapshots newer than the latest ingested one are picked up here; history is loaded once through
 * {@code POST /api/admin/govdata/backfill}, so a fresh deploy never starts a multi-gigabyte download on its own.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class GovDataIngestJob {

    private final GovDataIngestUseCase ingest;

    @Value("${app.govdata.enabled:true}")
    private boolean enabled;

    @Scheduled(cron = "${app.govdata.ingest-cron:0 30 6 * * *}", zone = "Europe/Sofia")
    public void ingestNewSnapshots() {
        if (!enabled) {
            return;
        }
        ingest.ingestNew("SCHEDULED");
    }

    @Scheduled(cron = "${app.govdata.eurostat-cron:0 0 7 * * MON}", zone = "Europe/Sofia")
    public void refreshEurostat() {
        if (!enabled) {
            return;
        }
        ingest.refreshEurostat();
    }
}
