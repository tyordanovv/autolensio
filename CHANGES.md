# Analytics Data-Correctness Refactor — API contract changes

Every change below is intentional. Fields whose math changed got **new names** so that
no consumer silently renders a mean as a median. If a name you used is gone, the
replacement is listed here.

## Statistical rules now enforced by the API (all endpoints)

- **Median + p25/p75, never mean**, for days-to-sell and prices. Sell-time and price
  distributions are right-skewed; the old averages overstated typical sell time.
- **Days-to-sell comes only from sold listings** (`is_for_sale = false`), delisted in the
  **last 90 days** (windowed on the new `delisted_at` column, not on listing date, and
  not on `updated_at`). Active listings supply asking-price context only.
- **≥ 2-day lifetime guard**: sold rows with `delisted_at - listing_created_at < 2` are
  treated as delete-and-repost churn and excluded from every sold-side statistic.
  (Real repost dedup is a separate future task; this guard is the placeholder.)
- **Two independent confidences** per stats block:
  - `dtsConfidence` (velocity) from sold count: RED < 5, AMBER 5–15, GREEN > 15
  - `priceConfidence` from sold + active count: same bounds
  Thresholds are configuration properties (`analytics.confidence.*`).
- **RED velocity ⇒ `dtsMedian`/`dtsP25`/`dtsP75` are `null`.** The API refuses to state
  an indefensible number; counts and the confidence enum stay populated. No UI logic
  may re-derive a number for a RED block.

## The canonical stats block (`stats` object)

Appears in both endpoints below:

```json
{
  "soldCount": 23,
  "activeCount": 12,
  "dtsMedian": 21,          // null when dtsConfidence == "RED"
  "dtsP25": 14,             // null when dtsConfidence == "RED"
  "dtsP75": 33,             // null when dtsConfidence == "RED"
  "dtsConfidence": "GREEN", // "RED" | "AMBER" | "GREEN"
  "priceP25": 8000,         // from SOLD prices
  "priceMedian": 9200,
  "priceP75": 11000,
  "askingMedian": 9900,     // median asking price of ACTIVE listings; nullable
  "askingGapPct": 8,        // % asking over sold; null if either side missing or price RED
  "priceConfidence": "GREEN"
}
```

## 1. Dashboard: three endpoints collapsed into one

**Removed:**

| Endpoint | Removed fields |
|---|---|
| `GET /api/dashboard/sold-performance` | `soldUnits`, `avgDaysToSell` (was a MEAN over the whole scrape history) |
| `GET /api/dashboard/activity-90d` | `active`, `soldLast90d` (window was on listing date) |
| `GET /api/dashboard/price-distribution` | `p25`, `median`, `p75` (unwindowed, whole history) |

**Replacement:** `GET /api/dashboard/overview` → array of:

```json
{
  "make": "BMW",
  "model": "320d",
  "computedGeneration": "G01",
  "stats": { ...canonical stats block... },
  "inventoryTrap": false
}
```

Old field → new field:

| Old | New |
|---|---|
| `soldUnits` (sold-performance) | `stats.soldCount` (now 90-day windowed on delist date + lifetime guard) |
| `avgDaysToSell` (mean) | `stats.dtsMedian` + `stats.dtsP25`/`dtsP75` (median + IQR; null when RED) |
| `active` (activity-90d) | `stats.activeCount` |
| `soldLast90d` | `stats.soldCount` |
| `p25` / `median` / `p75` (price-distribution) | `stats.priceP25` / `stats.priceMedian` / `stats.priceP75` (90-day sold window) |
| — | `stats.askingMedian`, `stats.askingGapPct` (new) |
| — (inventory traps had no endpoint) | `inventoryTrap` boolean: `activeCount >= 10 AND dtsMedian != null AND dtsMedian > 45` (thresholds via `analytics.inventory-trap.*`) |

The old sold-performance behavior of silently hiding configs with < 5 solds is gone:
rows are always returned with counts, and thin velocity samples carry
`dtsConfidence: "RED"` with null dts fields instead of disappearing.

**All dashboard lists are client-side sorts/filters of this ONE response:**

- *fastest sellers* — keep `stats.dtsConfidence == "GREEN"`, sort `stats.dtsMedian` asc
- *inventory traps* — keep `inventoryTrap == true`
- *volume leaders* — sort `stats.soldCount` desc
- *price overview* — read `stats.priceMedian` (`priceP25`–`priceP75`) per row

## 2. Detail page: `GET /api/cars/{make}/{model}/{generation}`

**New request params:** `gearbox` (string, optional), `allWheelDrive` (boolean, optional) —
same semantics as the existing optional filters. Note: `allWheelDrive=false` also matches
cars whose drivetrain could not be determined from listing extras.

**Response shape (old → new):**

| Old | New |
|---|---|
| — | `stats` — canonical stats block for the whole filtered scope (headline numbers) |
| — | `priceSweetSpot` — `{ "bucket": "8-9k", "dtsMedian": 12, "soldUnits": 9 }` or null; the price bucket with the lowest median days-to-sell among buckets with ≥ 5 solds. Never produced from a thinner bucket. |
| — | `mileageSweetSpot` — same shape over mileage buckets |
| `fuelGearboxStats[]` `{ fuelType, gearbox, listingsCount, avgPrice, avgDaysOnMarket }` | `fuelGearboxStats[]` `{ fuelType, gearbox, stats }` — per-group canonical stats block; groups with active listings but no solds now appear (price context) |
| `velocityByPrice[]` `{ priceBucket, soldUnits, avgDaysToSell }` | `velocityByPrice[]` `{ priceBucket, soldUnits, dtsMedian, confidence }` — `dtsMedian` null when `confidence == "RED"`. **Sort changed:** confidence desc, then dtsMedian asc — a 1-sale bucket can never rank above a 20-sale bucket. |
| `velocityByMileage[]` `{ mileageRange, soldUnits, avgDaysToSell }` | `velocityByMileage[]` `{ mileageRange, soldUnits, dtsMedian, confidence }` — same rules |
| `soldUnitsTrend[]` `{ date, soldUnits }` (daily) | `soldUnitsWeeklyTrend[]` `{ weekStart, soldUnits }` — grouped by ISO week (Monday); daily granularity was noise |

Data-population changes behind the same endpoint:

- sold rows are now windowed on **delist date** (90 days) — previously the entire scrape
  history was aggregated, and the sell date silently moved whenever anything touched the row
- the ≥ 2-day lifetime guard removes delete-and-repost "ultra-fast sales"
- rows without `listing_created_at` are excluded everywhere (previously they inflated
  group counts while being excluded from day averages)

## 3. Frontend rendering contract (login-anchor)

The UI targets non-technical users and must require **zero statistical literacy**:

- Never display the words "median", "percentile", "p25/p75", "confidence".
- Price: `Типична цена: {priceMedian} € ({priceP25}–{priceP75})`
- Sell time: `Продава се за ~{dtsMedian} дни ({dtsP25}–{dtsP75})`.
  When the dts fields are null: `Няма достатъчно данни за скорост на продажба` — never a
  number, never a dash pretending to be a number.
- Confidence renders ONLY as a colored dot (green/amber/red) with tooltip
  `Базирано на {soldCount} продадени коли`.
- Asking gap: `Обявите искат средно {askingGapPct}% повече, отколкото се плаща реално`
  (hide the line when null).
- Sweet spot: `Най-бързо се продават коли на цена {bucket} (~{dtsMedian} дни)` (hide when null).
- Dashboard lists are client-side derivations of `/api/dashboard/overview` as listed in §1.
- Remove any client-side sample-size filtering (e.g. the old `listingsCount >= 5` filter
  and the client-computed "sweet spot" sorted by `avgDaysToSell`) — the API now owns
  those rules.

## 4. Infrastructure notes

- New column `car_offers.delisted_at` (Flyway V13): set by the scraper exactly once per
  sale cycle when `is_for_sale` flips true→false, cleared on revive. Backfilled from
  `updated_at::date` for pre-existing sold rows.
- The nightly all-wheel-drive standardization job now runs as a native bulk UPDATE and
  no longer bumps `updated_at` on the rows it touches.
- Cache regions renamed `soldRawOffers` → `soldRawOffersV2` (+ new `activeRawOffersV2`)
  with a canonical full-field key, so no pre-refactor cache entry survives deployment.
- **Deployment order:** deploy this service first (Flyway V13 creates `delisted_at`),
  then the updated scraper — its new flip/revive SQL references `delisted_at` and would
  fail against a database without the column. Both must be live before the next scrape
  run that follows the AWD job's first execution.
