package com.autolendio.autolendio_analytics.application.dto.govdata;

import java.time.Instant;
import java.time.LocalDate;

/** What happened to one source dataset; persisted as a gov_source_snapshots row. */
public record SnapshotRecord(
        Long id,
        String source,
        String datasetUri,
        String datasetName,
        Instant datasetUpdatedAt,
        LocalDate periodFrom,
        LocalDate periodTo,
        Status status,
        int flowRows,
        String notes,
        Instant ingestedAt
) {
    public enum Status { INGESTED, FAILED, SKIPPED }
}
