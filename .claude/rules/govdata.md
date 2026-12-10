---
paths:
  - "services/api/**/govdata/**"
  - "services/api/**/GovData*"
  - "services/api/**/MarketRegistration*"
  - "services/api/**/db/migration/V41__*"
---

# Government registration data (`application/service/govdata/`)

Official first registrations of passenger cars (category M1) from МВР's open data on data.egov.bg (organisation 113, CC-BY — every surface must credit "МВР, data.egov.bg"), plus Eurostat fleet series. Stored in V41's `gov_source_snapshots` (one row per dataset looked at), `gov_registration_flows` (monthly flows), `gov_model_aliases` (raw МВР make/model → catalog model) and `eurostat_observations`, all over plain `NamedParameterJdbcTemplate` in `adapter/out/persistence/adapter/govdata/` — a month is tens of thousands of rows written at once, which is batch-insert work, so these tables deliberately sit outside the "all analytics SQL lives in `CarOfferAnalyticsRepository`" rule.

- **First registration ≠ sale.** These count imports and new cars entering the register; cars changing owners inside Bulgaria never appear. No copy built on them may say "sold". They are also **model level only** — the registry has no generation or model year — so they never mix into a generation's scraped stats.
- **Flows, never year-to-date.** МВР publishes one dataset per month whose tables are year-to-date; `GovDataIngestService` stores this snapshot minus the previous one of the same year, both downloaded fresh, so re-ingesting or backfilling in any order gives the same rows. A missing month upstream is bridged and recorded in `months_covered`. Cells that shrink between snapshots (МВР corrections, ~1 in 12k) are clamped to 0 and counted in the snapshot's `notes`.
- **An unreadable table is absent, not zero.** Tables and columns are matched by name (the resource numbering changed three times and 2020-21 headers are spelled differently). A table whose header cannot be read — e.g. the January 2026 republish, which wrapped the rows one array deeper — is left out for that month with a note, and the next month is not derived against it either; diffing against "nothing" would book the whole year-to-date as one month.
- **Which datasets.** One per period (the most recently updated wins when МВР published a period twice), period taken from the first-registration table's name, then the description, then "към дата 01.MM.YYYY" (= 1 January to the day before). Make/model tables start in August 2020; region/power/fuel ones in 2022. The FUEL table has no vehicle-type column, so it is only ever read through a mapped car model.
- **Aliases.** МВР writes Latin names in Cyrillic, by sound or letter by letter ("БМВ 320 Д Х ДРАЙВ", "ТОЙОТА Ц ХР", "ФОЛКСВАГЕН АЙ ДИ 3"). `ModelAliasSuggester` reads each token several ways plus a small fix table, takes the longest run of leading tokens equal to a catalog model (catalog names compared without spaces/hyphens, "3 Series"/"C Class" also as "3"/"C"), and BMW numeric codes map to their series. A raw string counts toward a model when CONFIRMED, or SUGGESTED at ≥ `alias-auto-min-confidence`. Admin decisions (CONFIRMED/REJECTED) are never overwritten by a re-suggest. Unmatched rows are mostly models we do not track (Touran, Polo, Dacia) — the review queue doubles as the onboarding list.
- **No automatic backfill.** The daily job only ingests snapshots newer than the latest ingested one (or just the newest when the table is empty); history is a one-off `POST /api/admin/govdata/backfill?from=2020-08` (background, ~40 MB per month, 409 while a run holds the lock). One ingest at a time, app-wide.
- **Eurostat publishes only the fleet total for Bulgaria, no age split**, so the fleet-age comparison stays empty; the fuel split is full for BG and partial for the EU aggregate. Surfaces hide empty sections.
- `GET /api/market/registrations/models?make&model` and `/overview` are not metered (no `trackQuery()`), like the garage benchmark.

## Configuration

Government data knobs under `app.govdata`: `enabled` (env `GOVDATA_ENABLED`), `ingest-cron` (daily 06:30 Sofia), `eurostat-cron` (Mondays 07:00), `egov-base-url`, `eurostat-base-url`, `mvr-organisation-id` (113 on data.egov.bg), and `alias-auto-min-confidence` (0.85).
