---
paths:
  - "services/api/**/*MarketSignal*"
  - "services/api/**/ModelLiquidity*"
  - "services/api/**/KaplanMeier*"
  - "services/api/**/MarketListing*"
  - "services/api/**/SignalExclusion*"
  - "services/api/**/SignalConfidence*"
  - "services/api/**/DepthTier*"
  - "services/api/**/MarketDepth*"
  - "services/api/**/ListingObservation*"
  - "services/api/**/db/migration/V42__*"
---

# Market signals ("Пазарни сигнали", `application/service/govdata/MarketSignalService`)

Per catalog model: national used imports (МВР) against mobile.bg liquidity, turned into supply cover and a STOCK / AVOID / NICHE / WATCH signal. Rules and their evidence: `research/gov-data-2026-10/HANDOFF.md` and report C; thresholds are `analytics.market-signals.*` (`MarketSignalPolicy`), documented in application.yml. The МВР data underneath is described in `.claude/rules/govdata.md`.

- **Supply cover** = live listings ÷ (used imports over 12 months / 12). The one import-based number with predictive value: ≤ 4 months ("Малко предлагане") sold 58% in 90 days vs 44% above 7 ("Наситен пазар"), robust to price/age/live-stock controls. Import volume alone and the import trend did **not** predict faster selling — rising imports went with *faster* selling — so WATCH needs slow liquidity on top, and no surface may claim "rising imports ⇒ oversupply".
- **Liquidity is the research definition, not the dashboard's.** `MarketListingPersistenceAdapter` streams every listing of every catalog model; `ModelLiquidityCalculator` computes STR90, days of supply (MDS), stale share and a **left-truncated Kaplan–Meier P30** (`KaplanMeier`, live listings censored, entry at the model's coverage start). Same sold-side rules as everywhere (delist date, ≥ 2 days). It sits in govdata JDBC rather than `CarOfferAnalyticsRepository` because it is a row stream, not a projection query. The market a model is compared with is the median across models with ≥ 30 live listings.
- **No look-ahead.** A run as of date D compares with the 12 complete МВР months ending no later than the month before D (`MarketSignalService.window`). STOCK needs thin cover in three import windows (last 12 m, 12 m ending a quarter earlier, last 6 m annualised). HIGH confidence needs the same signal with liquidity **reconstructed 28 days earlier** from `delisted_at`, ≥ 100 sold and live, and (STOCK/NICHE) P30 − 1.28·SE above the market. Everything else signalled is MEDIUM; there is no LOW.
- **Gating (`SignalExclusion`), first match wins:** scrape scope floored above `max-scope-floor-year` (2005; МВР counts every model year, so a later `ot-YYYY` floor makes cover read falsely thin — on the July snapshot a 2011 tolerance called 3 Series and Astra "thin"), coverage < 120 days, no counting alias, < 120 imports/year, < 30 live listings. Excluded models get neither cover nor signal; the model page says why, dashboard rows show no chip.
- **History is the track record.** `market_signal_runs` / `market_signals` (V42) are append-only, one run per as-of date (unique; a second persist 409s). `MarketSignalJob` (right after any ingest or backfill that stored new МВР data — the `GovDataIngested` event — plus a daily 07:30 Sofia fallback; `app.market-signals.enabled`) stores a run only when none exists this month or a newer МВР month landed, never on less than 22 of the 24 months it needs, then drafts that month's "Пазарни сигнали" campaign (`email_campaigns.kind = MARKET_SIGNALS`, `MarketSignalsEmailTemplates`) for an admin to review and send — never sent automatically, because these are automated claims about named models.
- **Re-validating rules:** `POST /api/admin/market-signals/compute?asOf=YYYY-MM-DD` is a dry run by default and returns every model's row; point it at a fresh prod snapshot's date. `MarketSignalSnapshotCheck` (test dir, not in the suite: `-Dtest=MarketSignalSnapshotCheck -DsnapDb=<db> -DasOf=<date>`) runs the same code against any local snapshot DB and writes a CSV.
- **Local snapshots hold market data only:** `pg_dump --no-owner -t car_offers -t car_generations -t scrape_endpoints -t 'gov_*' -t eurostat_observations -t 'market_signal*' <prod db> > market.sql` is everything this check and the analytics read. A full dump would put every account, lead and token on a laptop.
- Dealer reads: `GET /api/market/signals` (the screen) and `/api/market/signals/depth` (cover for every model — dashboard chip, model page, garage context). Not metered. Every surface carries the no-liability disclaimer and credits МВР; first registrations are never called sales.

## Configuration

`app.market-signals.{enabled,cron}` (env `MARKET_SIGNALS_ENABLED`, `MARKET_SIGNALS_CRON`) and the rule thresholds under `analytics.market-signals.*`.
