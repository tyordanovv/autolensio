package com.autolendio.autolendio_analytics.domain.model.govdata;

/**
 * Published when a government-data ingest run (daily or backfill) has stored at least one new МВР snapshot.
 * Market signals react to it, so new data reaches the screen the day МВР publishes it rather than the next
 * scheduled check.
 *
 * @param snapshots snapshots ingested successfully in this run
 */
public record GovDataIngested(String trigger, int snapshots) {
}
