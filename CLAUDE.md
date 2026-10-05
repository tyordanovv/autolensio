# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

```bash
# Run the app (requires PostgreSQL running via docker-compose)
./mvnw spring-boot:run

# Build JAR
./mvnw clean package -DskipTests

# Run all tests
./mvnw test

# Start local PostgreSQL (port 5439, DB: carliquidity)
docker-compose up -d

# Docker build (build JAR first)
./mvnw clean package -DskipTests && docker build -t autolendio-analytics .
```

Tests use Testcontainers for integration tests (`CarOfferRepositoryIT`) — no manual DB setup needed for those.

## Architecture

This is a **Hexagonal Architecture** (Ports & Adapters) Spring Boot app exposing a Car Liquidity Analytics REST API. Java 25, Spring Boot 4.0.1, PostgreSQL 15.

### Layer flow

```
HTTP → adapter/in/web/controller → application/service → domain → adapter/out/persistence
```

- **`domain/`** — Pure Java. Domain models with inner `record` value objects (e.g. `User.UserId`, `User.Email`), port interfaces in `port/in/` (use case contracts) and `port/out/` (repository contracts), and domain exceptions.
- **`application/`** — Use case implementations, DTOs (commands, views, queries), mappers. `ModelAnalyticsQueryService` fetches raw sold + active offers once, then `SoldCarAnalyticsCalculator` derives all per-slice stats in Java. Every stats block is built through `ConfigStatsFactory`, which applies the confidence policy and the RED⇒null gating (see CHANGES.md). It also carries `staleSharePct` — the share of listings that are **still up** and have been live past `analytics.aging.stale-after-days` (90) — gated on `activeCount` alone rather than on either confidence enum, since both of those are driven by `soldCount` while this is measured purely on the active side. Keep it out of the `dts*` fields: those describe cars that sold, and pooling a censored observation into them would inflate the number every surface quotes as "how long this takes to sell". The window is **absolute, not a percentile**: a share defined by the slice's own p75 is 25% for every slice by construction and says nothing, while 90 days separates real models hard (0% of Mazda CX-30 listings vs 85% of Honda Civic 11th Gen). `service/` is grouped by domain — `auth/`, `analytics/`, `car/`, `consumer/`, `system/`, and `admin/` (the admin-only write paths: admin email, car-model onboarding, scrape endpoints). New services go in one of these, not at the root; anything shared by two of them (the comparables ladder, the price-band policy) lives in `application/comparables/` instead, so the ArchUnit slices rule can keep the modules independent.
- **`adapter/in/web/`** — REST controllers, request/response DTOs, security classes (`CustomUserDetails`, `CustomUserDetailsService`).
- **`adapter/out/persistence/`** — JPA entities, Spring Data repositories, port implementations, and JPA projections for native SQL result mapping.
- **`infrastructure/`** — JWT (`JwtTokenProvider`, `JwtAuthenticationFilter`), `SecurityConfig`, `CacheConfig`, `GlobalExceptionHandler`.

### Security

- Stateless JWT auth, HMAC-SHA. Token has 1-hour expiry by default.
- Public endpoints: `/api/auth/**`, `GET /api/public/email-tracking/**` (email open-tracking pixel), `/actuator/health`, `OPTIONS /**`.
- Every request validates JWT and reloads `CustomUserDetails` (user + plan from DB).
- Authorities: `ROLE_USER`, `PLAN_<type>` (FREE/BASIC/PREMIUM/ENTERPRISE), `ROLE_ADMIN` (for emails in `security.admin-emails`).
- CORS allows all origins; credentials disabled.

### Database

- PostgreSQL at port 5439 (non-standard) to avoid conflicts. Local DB name: `carliquidity`.
- Flyway manages schema. Migrations in `src/main/resources/db/migration/`, schema: `public`.
- `car_offers.prices` is a `JSONB` column storing a JSON array of price snapshots. Queries use `prices->-1->>'price'` for the latest price. Two custom JPA converters handle JSONB: `JsonMapConverter` and `PriceHistoryJsonConverter`.
- All analytics SQL lives in `CarOfferAnalyticsRepository` as `@Query` native queries with JPA projection interfaces in `adapter/out/persistence/projection/`.
- `car_offers.delisted_at` is the sell/delist date (set once by the scraper on the true→false flip, cleared on revive). All sold-side analytics window on it (90 days) with a ≥2-day lifetime guard; `updated_at` must never be used for day math — it is a generic audit column.
- Known data caveat: a "sold" row is really "delisted at its last asking price", and dealer delete-and-repost bumps make a large share of them fake sales (~38% of recent sold rows in prod data match a near-identical successor listing). A stats-level dedup was prototyped and deliberately **rejected** — without a full seller identity in `car_offers` you can't reliably tell "same car re-posted" from "similar car", and reposts are often the same offer revived. `car_offers.dealer_url` (V30) is the first piece of that identity, but it only covers marketplace dealers with a storefront and only rows whose detail page was parsed since V30 — revisit revive/repost tracking once its coverage is meaningful. Until then sold-side stats include this churn; `MarketPriceBandResolver` (shared by the consumer report and the dealer garage benchmark) is the only guard (see below).
- Dealer identity on `car_offers` (V30): `dealer_url`/`dealer_name`/`dealer_location`, parsed by the scraper from the detail page's `div.dealer` block (NULL for private sellers and pre-V30 rows), plus a partial index on `dealer_url`. `dealer_url` is stored normalized (`https://<host>.mobile.bg`, lowercase, no trailing slash) — `StorefrontUrls.normalize` is the canonical algorithm and is a **cross-language contract** with the scraper's `normalize_storefront_url` (parsers.py); the two must stay identical because `users.storefront_url` is matched against `dealer_url` by string equality. `stampDealerUrl` (`CarOfferCommandPort`) is the analytics app's only write into `car_offers`: a storefront scan listing an offer proves ownership, so imports stamp `dealer_url` onto already-known rows (native update, so `updated_at` doesn't move).
- `scrape_endpoints` (V21) replaces the scraper's old `endpoints.txt` file — one row per (url, make, model) the scraper polls. Managed via `ScrapeEndpointController` (`/api/admin/scrape-endpoints`, admin only); the scraper reads it directly (`PostgresDB.fetch_scrape_endpoints()` in the scraper repo). Kept as a separate table from `car_generations` rather than merged into it — the two have different cardinality (one scrape URL per model vs. one row per generation), so merging would mean duplicating the URL across every generation row of a multi-generation model.

### Scraper integration

`ScraperHttpAdapter` is the only thing that talks to the scraper service (`app.scraper.base-url`, default `http://localhost:8080`). It implements two ports: `ScraperMetricsPort` (`GET /metrics` — nightly-scheduler health) and `ScraperRunPort` (`POST /run` to trigger a scrape, `GET /run` to poll it). Timeouts are deliberately short (3s connect / 5s read): every call is either a cheap read or the scraper's synchronous "resolve the selection and take the lock" step, so nothing here ever waits on the ~2h scrape itself.

**Runs are globally exclusive, and the lock is shared with the nightly scheduled run (21:25, ~1.5-2h).** Two consequences the API is built around:

- A `POST /run` while anything is running gets a 409 → `ScraperBusyException` → our 409 `SCRAPER_BUSY`, with `details.currentRun` showing what holds the lock. This means **retry later**; nothing auto-retries, since hammering a two-hour run is pointless load.
- Conversely, a manual run still going at 21:25 **skips that night's scheduled run**. So `ScraperRunService` estimates the finish time (`app.scraper.minutes-per-endpoint` × endpoint count) against the scraper's own `next_run_scheduled` and returns a `MAY_SKIP_NIGHTLY` warning on the 202 when the run would overrun it. It warns rather than blocks — the admin may have meant it. The due time is read from the scraper rather than hardcoded to 21:25, so rescheduling on that side does not silently make this wrong.

`ScraperRunStatus.UNAVAILABLE` (scraper unreachable) is deliberately distinct from `IDLE` — conflating them would make a UI offer a "Start run" button that can only fail. Scraper-side 401/503 (bad token, manual runs not wired up) are *our* misconfiguration, not the caller's, so they surface as 502 `SCRAPER_UNAVAILABLE`, never as a 4xx blamed on the admin.

`SystemStateDto` carries `manualRun` alongside `scraper`, so the existing 5s `/topic/system-state` websocket push (`SystemStatePublisher`) live-updates a run with no client polling — one extra scraper call per tick app-wide, not per client.

### Subscription enforcement

`UsageTrackingService.canUserQuery()` checks per-plan monthly quotas before each analytics query, and `trackQuery()` records the query afterwards (an audit row in `user_analytics_usage` + counters in `user_usage_limits`). FREE: 5 models / 50 queries; BASIC: 20 models / 500; PREMIUM: 100 models / unlimited; ENTERPRISE: unlimited.

**Metering and enforcement are separate switches.** `analytics.usage.enforce-quota` (env `USAGE_ENFORCE_QUOTA`) decides whether an over-quota request is actually rejected, and it is **off**: nothing writes `user_subscription_plans`, so every user resolves to FREE by fallback, and enforcing 5 models/month would lock out pilot dealers with no paid tier to move to. While off, an over-quota query is served and logged at INFO ("would have exceeded") — that log is the demand signal for pricing the paid tiers. Turn it on together with billing. Tracking runs only after a query succeeds (a failed query must not count against the user) and is failure-isolated: a tracking error is logged at ERROR and never breaks the response — deliberately loud, because with enforcement on a silently failing tracker would hand out unlimited usage.

### Caching

In-memory `ConcurrentMapCacheManager` (no TTL) with 2 caches on the raw-offer queries: `soldRawOffersV2` and `activeRawOffersV2`. Cache key: `CarOfferFilterQuery.cacheKey()` — a canonical string over all filter fields (never `hashCode()`). Both caches are cleared at the end of the nightly `DataStandardizationJob` (03:00) — without that, the sliding 90-day sold window and the standardization rewrites would stay invisible until redeploy.

## Key configuration

All runtime knobs in `src/main/resources/application.yml`. Environment variable overrides: `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`. JWT secret via `app.jwt.secret` (must be ≥32 chars in production). Admin emails via `security.admin-emails` list. `app.notifications.new-registration-recipients` (env `NEW_REGISTRATION_RECIPIENTS`, comma-separated) is the internal team list alerted on every registration by `RegistrationNotificationSender` — separate from `security.admin-emails`, which grants `ROLE_ADMIN`.

Scraper knobs under `app.scraper`: `base-url` (env `SCRAPER_BASE_URL`), `token` (env `SCRAPER_TOKEN` — empty means no `Authorization` header is sent; the scraper only enforces one when configured on its side), and `minutes-per-endpoint` (env `SCRAPER_MINUTES_PER_ENDPOINT`, default `0.9`), the per-endpoint runtime estimate behind the `MAY_SKIP_NIGHTLY` warning. `0.9` is the pessimistic end of the observed 90-120 min for ~139 endpoints — better to over-warn about skipping a nightly than under-warn.

Production overrides in `application-prod.yml` — the placeholder `<HOST>/<PORT>/<DB_NAME>` values must be replaced before deploying. **`app.scraper.base-url` defaults to `localhost:8080`; it must point at the real scraper wherever this API is deployed, or manual runs will 502.**

## REST API (port 8081)

| Controller | Path prefix | Auth |
|---|---|---|
| `AuthController` | `/api/auth` | Public |
| `DashboardController` | `/api/dashboard` | Required |
| `CarModelAnalyticsController` | `/api/cars` | Required |
| `AnalyticsConfigurationController` | `/api/analytics-configurations` | Required |
| `CarGenerationController` | `/api/v1/car-generations` | Required |
| `DealerCarController` | `/api/dealer/cars` | Required (`/all` is admin only) |
| `DealerImportController` | `/api/dealer/imports` | Required |
| `GarageBenchmarkController` | `/api/dealer/garage` | Required |
| `AdminEmailController` | `/api/admin/emails` | Admin only |
| `ScrapeEndpointController` | `/api/admin/scrape-endpoints` | Admin only |
| `CarModelAdminController` | `/api/admin/car-models` | Admin only |
| `ScraperRunController` | `/api/admin/scraper` | Admin only |
| `DealerAnalyticsAdminController` | `/api/admin/dealers` | Admin only |
| `DataQualityAdminController` | `/api/admin/data-quality` | Admin only |
| `CrmNoteController` | `/api/admin/crm` | Admin only |
| `SystemStateController` | `/api/system` | Required |
| `UserProfileController` | `/api/users` | Required (`/all` is admin only) |
| `EmailTrackingController` | `/api/public/email-tracking` | Public (tracking pixel) |
| `ConsumerReportController` | `/api/public/consumer-reports` | Public (landing-page lead form) |
| `EmailPreferencesController` | `/api/public/email-preferences` | Public (unsubscribe-token link) |

`GET /api/v1/car-generations` is also public (the landing-page form builds its selects from it) and is **role-aware**: anonymous/normal callers get only `is_active = true` generations, while an admin (valid JWT with `ROLE_ADMIN`) also gets deactivated ones — the controller inspects the injected `Authentication` and passes `includeInactive` into `FetchCarGenerationsUseCase.fetchAll(boolean)`. Each generation carries an `active` flag and a nullable `imageUrl` (`car_generations.image_url`, V25) — an externally hosted display photo the dashboard shows for the selected car; the frontend falls back to any generation of the same model that has one, and renders nothing when none do, so per-model images just mean setting one URL per model. `PATCH /api/v1/car-generations/active` (admin only, `CarGenerationStatusService`) flips `car_generations.is_active` for one generation identified by its natural key `(make, model, generationName)`; deactivating only hides it from the public catalog, it deletes nothing. `PATCH /api/v1/car-generations/image` (admin only, `CarGenerationImageService`) sets or clears (`imageUrl` null/blank) the photo the same way; onboarding can also set it via an optional `imageUrl` per generation in `POST /api/admin/car-models`. All other `CarGenerationController` behavior needs auth context as before. `POST /api/admin/car-models` (`CarModelAdminController` → `CarModelOnboardingService`) onboards a model in one transaction: it creates the scrape endpoint **and** its `car_generations` rows together (so the scraper never has an endpoint with no matching generation), snapping `make`/`model` to the casing already in `car_generations` — for a genuinely new make the trimmed input becomes canonical (no auto-title-casing, so `BMW`/`VW` stay intact). This is the drift-safe write path; direct DB inserts still bypass it, so `car_generations` casing is only guaranteed for models added here. Editing/deleting individual endpoints stays on `ScrapeEndpointController`. Consumer valuation flow (`/sell` and `/buy`): `ConsumerValuationService` stores the lead in `consumer_leads` (PK `email` + `intent`, 15-min per-email-per-intent resend cooldown) and emails a report via `ConsumerReportEmailTemplates` — same numbers, intent-specific copy (logo from `app.mail.logo-url`, text header when unset). The report's slice comes from the shared `ComparableSliceResolver` and its band from `MarketPriceBandResolver` (both in `application/comparables/`, see below) — the same two components the dealer garage benchmark uses, so the two surfaces cannot quote different numbers for the same car. At most one scope note + one caution note per email.

### Dealer-facing and admin dealer views

`DealerCarController` (`/api/dealer/cars`, `DealerCarService`) is the dealers' own inventory — `dealer_cars` rows they enter by hand, unrelated to the scraped `car_offers`. Writes are ownership-checked (`loadOwned` → 403 on someone else's car). `GET /api/dealer/cars/all` is the admin cut and returns `AdminDealerCarResponse`, which is `DealerCarResponse` plus `dealershipName`/`firstName`/`lastName`; the dealer's own `GET` keeps the plain `DealerCarResponse` so dealer identity never appears in a non-admin payload. `daysOnMarket` is derived in the response DTO and is null unless both `publishedAt` and `soldAt` are set — it is not "days so far". Both admin list endpoints here are unpaginated.

`DealerImportController` (`/api/dealer/imports`, `DealerOfferImportService`) imports a dealer's mobile.bg storefront: `POST` (body: `storefrontUrl`) runs async on a single shared worker thread (one active job per user, 409 `IMPORT_ALREADY_RUNNING`; status is in-memory only, polled via `GET /status`) — scan the storefront via the scraper's `/storefront/scan`, map already-known offers by `platform_id`, fetch the missing ones in batches of 10 via `/offers/import` (the scraper writes the `car_offers` rows), and mark offers that vanished since the last import delisted. Mappings live in `dealer_imported_offers` (V27; `(user_id, car_offer_id)` unique) with `photo_url`/`offer_url` captured at scan time and a dealer-set `purchase_price` (V29, `PATCH /{id}/purchase-price`); reads join live to `car_offers`, so prices and delisting are always current. On a successful scan the normalized URL is persisted to `users.storefront_url` (V31, not unique — two accounts may claim one storefront) and known rows get `dealer_url` stamped. **After the first import, no re-import is needed to stay current**: the scraper reads `users.storefront_url` nightly and auto-inserts mappings (`ON CONFLICT DO NOTHING`, so it never touches `purchase_price` or Java-refreshed fields) for new offers whose parsed `dealer_url` matches — the shared Postgres is the integration, no scraper→API calls. Deploy order when schema changes: analytics (Flyway) first, scraper second.

**Reserved ("капариран") cars and partial scans.** mobile.bg marks a car whose deposit is taken with a badge and replaces its price with "Запитване". The scan reports it as `reserved`; the scraper records it as **sold at its last real price** (no price only when it was never seen priced) and no longer appends `null` to `prices` for a price-less listing — see the scraper's CLAUDE.md. The import counts them (`reserved` on the status) and, for an already-known offer that is still open, sends it through `importOffers` as well so the scraper closes it; its mapping is written up front, so a title the matcher misses can't drop it, and its outcome is not counted twice. The scan also reports `complete` (false when a page failed or the 30-page cap was hit): the "vanished since last import → mark delisted" diff runs **only on a complete scan**, because a dropped page would otherwise record every car on it as sold in shared market data. A skipped diff is reported as `incompleteScan`.

**Storefront link at registration.** `RegisterRequest.storefrontUrl` is optional (the "Автокъща" step of the registration form); it is normalized and checked against `StorefrontUrls.isStorefront` (mirrors the scraper's `STOREFRONT_URL_PATTERN`) since registration cannot scan it, and is held in `users.pending_storefront_url` (V36) — never in `storefront_url`, which means "a scan succeeded" and drives the nightly auto-mapping. `VerifyEmailService` clears it and starts the import **after commit** (the import's worker writes the same `users` row), failure-isolated so a scraper outage never fails verification; the dealer sees progress and any failure in the garage.

The imported-offer read model carries the full `car_offers` spec (`generation`/`ps`/`fuel`/`gearbox`/`allWheelDrive`/`listedAt`, plus a derived `daysListed`) rather than just make/model/year/km — those fields are what the benchmark below needs to locate the car's comparable slice, and the join already has them in hand. Unlike `DealerCarResponse.daysOnMarket`, `daysListed` is also populated while the car is still for sale ("days so far"), because that is the number the aging signal ranks against the ages of the live listings the car competes with.

`GarageBenchmarkController` (`GET /api/dealer/garage/benchmarks`, `GarageBenchmarkService`) is the verdict layer over the garage: for every car the dealer still has on the market — imported offers **and** `dealer_cars`, keyed by `(source, itemId)` — it returns the market band for that car's own slice, the gap to it (`priceDeltaPct`, `verdict`), where the asking price ranks among live listings (`pricePercentile`), how long it has sat relative to live competition (`agingVerdict`, `agePercentile`, and the `slow`/`stuckDaysListed` cuts it was judged against, from `MarketAgingResolver`) alongside the sold-side `expectedDaysToSell`, margin at asking and at market, and the resolved `analyticsLink`. Design notes that matter:

- **Nothing here is a second statistics path.** Comparables come from `ComparableSliceResolver`, the band from `MarketPriceBandResolver`, and the long-stayer call from `MarketAgingResolver` — the same shared components behind the public consumer report — so a dealer and a consumer asking about the same car cannot be shown different numbers, and the relist-churn guard on "sold" prices applies to dealers too.
- **`analyticsLink` is the accepted rung's filter, computed server-side.** The frontend turns it into `/analytics/:make/:model/:generation?minPs=…`, so following the link can never land on a wider or narrower population than the verdict came from. Rebuilding those bounds client-side would drift the moment the ladder changes.
- **Closed cars get no verdict** (delisted imports, `SOLD` manual rows). Their asking price is history, and "sold" in this data really means "delisted at the last asking price".
- **No `trackQuery()`.** These are not user-initiated model queries; one garage view would otherwise record a dozen and destroy the demand signal `user_analytics_usage` exists to collect.
- One batch endpoint rather than per-card lookups: the underlying raw-offer queries are cached per `CarOfferFilterQuery.cacheKey()`, so a garage of same-model cars collapses onto a handful of distinct queries.
- Verdict thresholds are policy under `analytics.garage.{at-market-pct,off-market-pct}` (3 / 10), deliberately wide — the band median carries sampling noise, and a verdict that flips on a €150 move trains dealers to ignore it.

### Shared comparables (`application/comparables/`)

`ComparableSliceResolver` finds the tightest slice of the market that still says something usable about **one specific car**, over an explicit ladder: PS-banded spec → spec without PS → year-widened spec (clamped to the generation's production years) → whole generation. First rung with a non-RED price confidence wins, and rungs are evaluated lazily so a well-covered spec never runs the wider queries. Kilometers deliberately outweigh year — the km window never widens on the way down, only the year does. High mileage compares in buckets (250–300k, 300k+) instead of a symmetric ±25k window. Gearbox is deliberately **not** a ladder dimension: narrowing on it as well empties most slices without changing the answer as much as km and year do.

`MarketPriceBandResolver` turns one slice's raw prices into the displayed p25/median/p75, trusting sold prices only when the sample is big enough **and** their median doesn't exceed the same slice's asking median (cars don't sell above ask, so sold-above-asking marks relist contamination); otherwise the band anchors on active asking prices reduced by the negotiation discount and reports `LISTING_ANCHORED` so every surface can say so.

`MarketAgingResolver` answers the other half — "has this car sat too long" — by ranking its `daysListed` against the slice's **live** listing ages (`ActiveCarRaw.daysListed`, selected in `findActiveOffers`), never against sold days-to-sell. That choice is load-bearing and was measured, not assumed: sold days-to-sell cannot see cars that never sold, so on prod data a per-model sold-p75 threshold flagged **44.3%** of live inventory and a flat 90-day cut **46.3%** — a warning that fires on half the market. Percentile cuts on the live pool are self-calibrating instead (`analytics.aging.{slow,stuck}-percentile` = p75/p90, so a quarter and a tenth of *every* slice). It reports `agePercentile` plus a `FRESH`/`NORMAL`/`SLOW`/`STUCK` verdict, and `UNKNOWN` rather than a guess below `min-sample-size` live comparables.

**Do not add a price or km sub-bucket to the aging grain.** Per-model normalization is the whole effect — live p75 age runs 28 days (Mitsubishi ASX) to 286 (Tesla Model 3), and a global cut flags between 0% and 76% of a model depending on which model — but everything below model level was tested against a placebo that resplits the same model at random into the same number of groups, and barely beat it: price quartile shifted age percentiles 3.37 points vs. the placebo's 2.53 (flip rate 2.88% vs 1.95%), generation 2.04 vs 1.65 (1.64% vs 1.18%). Km does not separate at all (median days-to-sell 47/46/46/48/44/42 across <50k…250k+). Roughly three quarters of the apparent bucket effect is small-sample jitter, bought by quartering the sample — so the resolver takes whatever rung the ladder accepted and falls back to the whole generation when it is thin, rather than partitioning further.

All three live outside `application.service.*` on purpose — they are shared by the `consumer` and `car` modules, and the ArchUnit slices rule keeps those modules from depending on each other. `ComparableSlice` carries its `CarOfferFilterQuery` out of the resolver deliberately: callers need to reproduce the exact scope elsewhere (a deep link, an email's scope note), and rebuilding it from the scope enum alone would drift.

`DealerAnalyticsAdminController` (`/api/admin/dealers`, `DealerAnalyticsAdminService`) answers "what has each dealer saved and searched". `GET /api/admin/dealers` lists every user with `active` (`users.is_active` — false until email verification flips it) and their `savedConfigurations`/`totalSearches` counts; the counts come from two `GROUP BY` queries (`countGroupedByUserId`, `countSearchesGroupedByUserId`) joined in Java against `UserQueryPort.findAll()`, so the list stays 3 queries regardless of dealer count rather than N+1. `GET /api/admin/dealers/{userId}/analytics?month=YYYY-MM` is the drill-down: saved configurations reuse `ConfigurationResponse` (identical to what the dealer sees on their own `/api/analytics-configurations`), and `searches` aggregates `user_analytics_usage` into one row per make/model/generation with `searchCount` + `lastQueriedAt`, newest first. `month` is optional and defaults to all time; it is a `YearMonth` bound with `@DateTimeFormat(pattern = "yyyy-MM")`, so a bad value 400s via the existing `MethodArgumentTypeMismatchException` handler. The month and all-time variants are **two separate `@Query` methods** rather than one `:month IS NULL OR ...` query — the null-parameter form leans on Hibernate type inference that can fail at runtime, and separate queries both hit `idx_user_month` cleanly. Note `user_analytics_usage` exists for quota enforcement (`UsageTrackingService`), so it records every query — these admin reads are the only thing that surfaces it as history. `GET /api/admin/dealers/market` (`DealerMarketCensusService`) is the other direction — the dealer market as the **scraper** sees it rather than as `users` sees it: `dealer_url` coverage as a share of all offers and of active ones, the distinct storefront count, how many are already claimed by an account, and one row per storefront (live inventory, 90-day sold count on the standard sold-side rules, `registered` flag) largest first. `registered = false` is the outbound list. Coverage is the point of the endpoint, not a footnote: `dealer_url` is NULL for private sellers and for anything not re-parsed since V30, so this ratio gates every per-dealer feature. Both this and the coverage query use an `EXISTS` subquery against `users.storefront_url` rather than a join — that column is deliberately not unique, and joining would double-count offers whenever two accounts claim one storefront.

`DataQualityAdminController` (`/api/admin/data-quality`, `DataQualityService`) puts a number on the delete-and-repost caveat that the ≥2-day lifetime guard only approximates. `GET /repost-rate?windowDays=90` counts sold rows whose near-identical twin appears within `analytics.repost-detection.max-gap-days` of the delist date, at a similar odometer (`km-tolerance`) and price (`price-pct`). It reports **two numbers that must not be summed**: `specMatchedPct` (spec+price only — an upper bound, since it also matches a genuinely similar car) and `dealerMatchedPct` (the same conditions **plus** the same `dealer_url` — a lower bound, since dealer identity is only parsed for some rows). `dealerMatched` is deliberately a strict subset of `specMatched` so the pair brackets the real rate instead of merely overlapping; quote them together or not at all. It is a self-join over the sold window with no supporting index — a diagnostic to run off-peak, never a dashboard widget. Nothing filters on it yet; it exists to size the problem before the guard is replaced.

The full admin user listing (with email, unlike the dealer-analytics view above) is `GET /api/users/all` (`UserProfileController` → `GetUserProfileService`), which reuses the same `UserProfileResponse` returned by a dealer's own `GET /api/users/me`. Both it and `DealerIdentity` (the `/api/admin/dealers` views) carry `phone` — `users.phone` from registration, null for accounts that never gave one and for every account created before V23.

### Admin CRM (`/api/admin/crm`)

`CrmNoteController` → `CrmNoteService` is the outbound-sales log over the customer base: notes on a dealer plus the date someone actually reached them. Admin-only in full, with no dealer-facing counterpart — a customer must never see what we wrote about them, which is why none of it hangs off `UserProfileResponse` (that DTO is shared with the dealer's own `/api/users/me`).

- `GET /contacts` is the roll-up the admin user list joins client-side: one row per customer that has notes, from a single `GROUP BY` (`summarizeGroupedByUserId`), so the list stays one extra query however many customers exist.
- `GET/POST /users/{userId}/notes`, `PATCH/DELETE /notes/{noteId}` are the log itself.

**There is no `users.last_contacted_at` column.** "Last contacted" is `MAX(contacted_on)` over the customer's notes (`user_crm_notes`, V35), so it cannot drift from the history that produced it — deleting the note that recorded a call also un-records the call, which is the honest outcome. `lastContactedOn` stays null while every note is note-only ("written about, never actually reached"), which is a different state from having no notes at all, and `lastNoteAt` is deliberately reported alongside it because writing a note is not contacting anyone.

`contacted_on` is a **`DATE`, not a timestamp**: an admin logs "I called them on the 20th", and storing that as an instant makes a late-evening call in Sofia render as the previous day in UTC. Future dates are rejected in the domain model as well as by `@PastOrPresent` — a typo'd year would otherwise win every "last contacted" comparison until real time caught up with it. Edits keep the original `author_user_id` (the note records who spoke to the customer; a typo fix must not rewrite that), and author name/email are resolved live from `users` at read time — batched through `UserQueryPort.findByIds`, never denormalized onto the row.

### Email consent, terms acceptance, and campaign opt-out

`users` (V33) carries `marketing_consent`/`marketing_consent_updated_at` (opt-in to admin campaign emails, set from the registration form's `marketingConsent` checkbox — checked by default, so opting out is an explicit uncheck rather than an explicit opt-in; `RegisterRequest.marketingConsentOrDefault()` also treats a missing value as consent, for older clients. V34 backfilled every pre-existing account to `true` to match), `terms_accepted_at`/`terms_version` (NULL for accounts created before this was tracked), and a stable `unsubscribe_token` (backfilled for every existing user, generated in `User.create()` for new ones — long-lived and reused across every send, unlike `admin_email_recipients.tracking_token` which is per-message). `RegisterUserService` rejects registration (400) when the client's `acceptedTermsVersion` doesn't match `app.legal-terms-version` — this **must stay identical to login-anchor's `TERMS_VERSION`** (`src/lib/legal.ts`), the same cross-repo-contract pattern as `StorefrontUrls.normalize`/`normalize_storefront_url`. `UserProfileResponse` (`/api/users/me` and `/all`) exposes all four consent/terms fields, so admins see opt-in status on the users listing for free, plus `storefrontUrl` (null until the dealer's first successful import) so the admin listing can show which accounts have inventory connected.

**Every `users` column must be carried by the `User` domain model, both ways through `UserEntityMapper`.** `UserPersistenceAdapter.save` maps the domain object into a *brand-new* `UserEntity` and merges it, so any column the model doesn't hold is written back as NULL. `storefront_url` was missing and therefore cleared on every ordinary save — including `AuthenticateUserService`'s `save(user.withLastLogin())`, i.e. on every single login, which silently disconnected the scraper's nightly auto-mapping. Fixed, and pinned by `UserEntityMapperTest`; add new columns to the model and both mapper directions together, or the same class of data loss returns.

`AdminEmailController` is the only bulk-email tool in the app, so every send it makes — `sendToAllActive` or an explicit `recipientUserIds` list — is treated as a campaign and filtered by `marketing_consent` in `AdminEmailService.resolveRecipients` (an explicit but opted-out recipient is silently dropped, not an error; zero consented recipients after filtering does 400). `AdminEmailDispatcher` batch-fetches each pending recipient's `unsubscribeToken` (`UserQueryPort.findByIds`, avoiding N+1) and appends an unsubscribe footer linking to `{app.frontend-url}/email-preferences?token=...`, alongside the existing tracking pixel.

Two ways to change consent: `PATCH /api/users/me/email-preferences` (authenticated, for the dealer's own `/profile` settings) and the public, unauthenticated `GET`/`PATCH /api/public/email-preferences?token=...` (the link target from the email footer — `EmailPreferencesController` → `ManageEmailPreferencesUseCase`). Both return the same `EmailPreferencesResponse` shape (`email`, `marketingConsent`, `marketingConsentUpdatedAt`). Unlike the tracking pixel, an unknown token here 404s instead of silently no-opping — the visitor needs to know the link is dead.
