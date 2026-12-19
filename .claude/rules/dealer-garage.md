---
paths:
  - "services/api/**/DealerCar*"
  - "services/api/**/AdminDealerCar*"
  - "services/api/**/*DealerImport*"
  - "services/api/**/DealerOfferImport*"
  - "services/api/**/ImportedOffer*"
  - "services/api/**/*Garage*"
  - "services/api/**/*Storefront*"
  - "services/api/**/CarOfferCommand*"
  - "services/api/**/VerifyEmailService*"
  - "services/api/**/RegisterRequest*"
  - "services/api/**/db/migration/V27__*"
  - "services/api/**/db/migration/V29__*"
  - "services/api/**/db/migration/V30__*"
  - "services/api/**/db/migration/V31__*"
  - "services/api/**/db/migration/V36__*"
---

# Dealer-facing views: inventory, storefront import, garage benchmark

## Dealer identity on `car_offers` (V30)

`dealer_url`/`dealer_name`/`dealer_location`, parsed by the scraper from the detail page's `div.dealer` block (NULL for private sellers and pre-V30 rows), plus a partial index on `dealer_url`. `dealer_url` is stored normalized (`https://<host>.mobile.bg`, lowercase, no trailing slash) — `StorefrontUrls.normalize` is the canonical algorithm and is a **cross-language contract** with the scraper's `normalize_storefront_url` (parsers.py); the two must stay identical because `users.storefront_url` is matched against `dealer_url` by string equality. Apart from retention, which clears the dealer from listings delisted more than 24 months ago (`DataRetentionService`), `stampDealerUrl` (`CarOfferCommandPort`) is the analytics app's only write of the dealer identity: a storefront scan listing an offer proves ownership, so imports stamp `dealer_url` onto already-known rows (native update, so `updated_at` doesn't move).

## Manual inventory

`DealerCarController` (`/api/dealer/cars`, `DealerCarService`) is the dealers' own inventory — `dealer_cars` rows they enter by hand, unrelated to the scraped `car_offers`. Writes are ownership-checked (`loadOwned` → 403 on someone else's car). `GET /api/dealer/cars/all` is the admin cut and returns `AdminDealerCarResponse`, which is `DealerCarResponse` plus `dealershipName`/`firstName`/`lastName`; the dealer's own `GET` keeps the plain `DealerCarResponse` so dealer identity never appears in a non-admin payload. `daysOnMarket` is derived in the response DTO and is null unless both `publishedAt` and `soldAt` are set — it is not "days so far". Both admin list endpoints here are unpaginated.

## Storefront import

`DealerImportController` (`/api/dealer/imports`, `DealerOfferImportService`) imports a dealer's mobile.bg storefront: `POST` (body: `storefrontUrl`) runs async on a single shared worker thread (one active job per user, 409 `IMPORT_ALREADY_RUNNING`; status is in-memory only, polled via `GET /status`) — scan the storefront via the scraper's `/storefront/scan`, map already-known offers by `platform_id`, fetch the missing ones in batches of 10 via `/offers/import` (the scraper writes the `car_offers` rows), and mark offers that vanished since the last import delisted. Mappings live in `dealer_imported_offers` (V27; `(user_id, car_offer_id)` unique) with `photo_url`/`offer_url` captured at scan time and a dealer-set `purchase_price` (V29, `PATCH /{id}/purchase-price`); reads join live to `car_offers`, so prices and delisting are always current. On a successful scan the normalized URL is persisted to `users.storefront_url` (V31, not unique — two accounts may claim one storefront) and known rows get `dealer_url` stamped. **After the first import, no re-import is needed to stay current**: the scraper reads `users.storefront_url` nightly and auto-inserts mappings (`ON CONFLICT DO NOTHING`, so it never touches `purchase_price` or Java-refreshed fields) for new offers whose parsed `dealer_url` matches — the shared Postgres is the integration, no scraper→API calls. Deploy order when schema changes: analytics (Flyway) first, scraper second.

**Reserved ("капариран") cars and partial scans.** mobile.bg marks a car whose deposit is taken with a badge and replaces its price with "Запитване". The scan reports it as `reserved`; the scraper records it as **sold at its last real price** (no price only when it was never seen priced) and no longer appends `null` to `prices` for a price-less listing — see the scraper's CLAUDE.md. The import counts them (`reserved` on the status) and, for an already-known offer that is still open, sends it through `importOffers` as well so the scraper closes it; its mapping is written up front, so a title the matcher misses can't drop it, and its outcome is not counted twice. The scan also reports `complete` (false when a page failed or the 30-page cap was hit): the "vanished since last import → mark delisted" diff runs **only on a complete scan**, because a dropped page would otherwise record every car on it as sold in shared market data. A skipped diff is reported as `incompleteScan`.

**Storefront link at registration.** `RegisterRequest.storefrontUrl` is optional (the "Автокъща" step of the registration form); it is normalized and checked against `StorefrontUrls.isStorefront` (mirrors the scraper's `STOREFRONT_URL_PATTERN`) since registration cannot scan it, and is held in `users.pending_storefront_url` (V36) — never in `storefront_url`, which means "a scan succeeded" and drives the nightly auto-mapping. `VerifyEmailService` clears it and starts the import **after commit** (the import's worker writes the same `users` row), failure-isolated so a scraper outage never fails verification; the dealer sees progress and any failure in the garage.

The imported-offer read model carries the full `car_offers` spec (`generation`/`ps`/`fuel`/`gearbox`/`allWheelDrive`/`listedAt`, plus a derived `daysListed`) rather than just make/model/year/km — those fields are what the benchmark below needs to locate the car's comparable slice, and the join already has them in hand. Unlike `DealerCarResponse.daysOnMarket`, `daysListed` is also populated while the car is still for sale ("days so far"), because that is the number the aging signal ranks against the ages of the live listings the car competes with.

## Garage benchmark

`GarageBenchmarkController` (`GET /api/dealer/garage/benchmarks`, `GarageBenchmarkService`) is the verdict layer over the garage: for every car the dealer still has on the market — imported offers **and** `dealer_cars`, keyed by `(source, itemId)` — it returns the market band for that car's own slice, the gap to it (`priceDeltaPct`, `verdict`), where the asking price ranks among live listings (`pricePercentile`), how long it has sat relative to live competition (`agingVerdict`, `agePercentile`, and the `slow`/`stuckDaysListed` cuts it was judged against, from `MarketAgingResolver`) alongside the sold-side `expectedDaysToSell`, margin at asking and at market, and the resolved `analyticsLink`. Design notes that matter:

- **Nothing here is a second statistics path.** Comparables come from `ComparableSliceResolver`, the band from `MarketPriceBandResolver`, and the long-stayer call from `MarketAgingResolver` (`.claude/rules/comparables.md`) — the same shared components behind the public consumer report — so a dealer and a consumer asking about the same car cannot be shown different numbers, and the relist-churn guard on "sold" prices applies to dealers too.
- **`analyticsLink` is the accepted rung's filter, computed server-side.** The frontend turns it into `/analytics/:make/:model/:generation?minPs=…`, so following the link can never land on a wider or narrower population than the verdict came from. Rebuilding those bounds client-side would drift the moment the ladder changes.
- **Closed cars get no verdict** (delisted imports, `SOLD` manual rows). Their asking price is history, and "sold" in this data really means "delisted at the last asking price".
- **No `trackQuery()`.** These are not user-initiated model queries; one garage view would otherwise record a dozen and destroy the demand signal `user_analytics_usage` exists to collect.
- One batch endpoint rather than per-card lookups: the underlying raw-offer queries are cached per `CarOfferFilterQuery.cacheKey()`, so a garage of same-model cars collapses onto a handful of distinct queries.
- Verdict thresholds are policy under `analytics.garage.{at-market-pct,off-market-pct}` (3 / 10), deliberately wide — the band median carries sampling noise, and a verdict that flips on a €150 move trains dealers to ignore it.
