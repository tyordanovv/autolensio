package com.autolendio.autolendio_analytics.application.dto.govdata;

import java.time.Instant;
import java.util.List;

/** In-memory state of the current or last ingest run, plus the most recent snapshot rows from the database. */
public record GovIngestStatusView(
        boolean running,
        String trigger,
        int processed,
        int total,
        Instant startedAt,
        Instant finishedAt,
        String lastError,
        List<SnapshotRecord> recentSnapshots
) {
}
