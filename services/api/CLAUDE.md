# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

This is the API service of the Autolensio monorepo; it lives in `services/api/` and every command below runs from that folder. Subsystem detail lives in `.claude/rules/*.md` at the repo root, path-scoped: each file loads automatically when a matching file is read or edited (see the index at the bottom). **If you are working on a subsystem without having opened one of its files yet — answering a question from grep results, planning a change — read its rule file directly first.**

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

Integration tests (`*IT`, e.g. `CarOfferRepositoryIT`, `TransportTripPersistenceIT`) use Testcontainers, so they need Docker but no manual DB setup. **`./mvnw test` does not run them**: there is no failsafe plugin, and surefire's defaults only pick up `*Test`/`*Tests`. Run them by name: `./mvnw test -Dtest='*IT' -Dsurefire.failIfNoSpecifiedTests=false`. The deploy workflow builds with `-DskipTests`, so nothing runs them in CI either.

## Architecture

This is a **Hexagonal Architecture** (Ports & Adapters) Spring Boot app exposing a Car Liquidity Analytics REST API. Java 25, Spring Boot 4.0.1, PostgreSQL 15.

### Layer flow

```
HTTP → adapter/in/web/controller → application/service → domain → adapter/out/persistence
```

- **`domain/`** — Pure Java. Domain models with inner `record` value objects (e.g. `User.UserId`, `User.Email`), port interfaces in `port/in/` (use case contracts) and `port/out/` (repository contracts), and domain exceptions.
- **`application/`** — Use case implementations, DTOs (commands, views, queries), mappers. `ModelAnalyticsQueryService` fetches raw sold + active offers once, then `SoldCarAnalyticsCalculator` derives all per-slice stats in Java, every block built through `ConfigStatsFactory` (confidence policy, RED⇒null gating, `staleSharePct` — see `.claude/rules/analytics-stats.md`). `service/` is grouped by domain — `auth/`, `analytics/`, `car/`, `consumer/`, `system/`, `admin/` (the admin-only write paths: admin email, car-model onboarding, scrape endpoints), `transport/`, `lifecycle/` (automated dealer emails reacting to garage events), and `govdata/` (official МВР registration data and Eurostat context). New services go in one of these, not at the root; anything shared by two of them (the comparables ladder, the price-band policy) lives in `application/comparables/` instead, so the ArchUnit slices rule can keep the modules independent.
- **`adapter/in/web/`** — REST controllers, request/response DTOs, security classes (`CustomUserDetails`, `CustomUserDetailsService`).
- **`adapter/out/persistence/`** — JPA entities, Spring Data repositories, port implementations, and JPA projections for native SQL result mapping.
- **`infrastructure/`** — JWT (`JwtTokenProvider`, `JwtAuthenticationFilter`), `SecurityConfig`, `CacheConfig`, `GlobalExceptionHandler`.

### Security

- Stateless JWT auth, HMAC-SHA. The access token has a 24-hour expiry by default (`app.jwt.expiration`, 86400000 ms); a refresh token renews it (next point).
- **Sessions and refresh tokens** (`AuthSessionService`): every sign-in (password, Google, email verification) starts a session. The access token carries its id in the `sid` claim and the response adds an opaque `refresh_token`. `POST /api/auth/refresh {refreshToken}` swaps it for a new pair (401 `INVALID_REFRESH_TOKEN` once the session is over), `POST /api/auth/logout {refreshToken}` ends the session (always 204). `JwtAuthenticationFilter` skips both, so the expired access token an app sends along can't 401 them. Only the SHA-256 of a refresh token is stored (`auth_refresh_tokens`, V44). Each one works once: a rotated token is still honoured for `app.jwt.refresh.reuse-grace-seconds` (60: two tabs renewing together), and reusing it after that revokes the whole session, because a copy was replayed. A session lives `idle-days` past its last renewal (60, env `JWT_REFRESH_IDLE_DAYS`) and never longer than `max-days` from sign-in (365, env `JWT_REFRESH_MAX_DAYS`). Changing the password ends the account's other sessions (this one is the request's `sid`), a password reset ends all of them, and `AuthSessionCleanupJob` deletes expired rows nightly (04:40 Sofia). Both apps renew silently: the carrier app in `src/lib/api.ts`, the dealer app in `src/lib/session.ts` through `authFetch`.
- **Password-reset and email-verification tokens** are stored as their SHA-256 too (V50, `TokenHash`): only a token just created carries the value for the email's link, and `findByToken` hashes what the link brought, so a link can only be sent when its token is created.
- Public endpoints: `/api/auth/**`, `GET /api/public/email-tracking/**` (email open-tracking pixel), `POST /api/public/email-tracking/*/click` (email click beacon), `/api/public/email-preferences` + `POST .../unsubscribe` (token-based preferences and RFC 8058 one-click unsubscribe), `POST /api/public/consumer-reports/**`, `GET /api/v1/car-generations`, `/actuator/health`, `OPTIONS /**`.
- Every authenticated request also touches `users.last_seen_at` through `UserActivityService` (in-memory throttle, at most one targeted UPDATE per user per hour). That is the activity field; `last_login_at` only moves on an explicit login.
- Every request validates JWT and reloads `CustomUserDetails` (user + plan from DB).
- **Google sign-in** (`GoogleSignInService`): `POST /api/auth/google` takes a Google Identity Services ID token, verified locally by `GoogleIdTokenVerifierAdapter` (Google's JWKS through `OutboundHttpClients`, audience = `app.google.client-id`, env `GOOGLE_CLIENT_ID`; empty = off, 503). It matches `users.google_subject` first, then email case-insensitively (linking on first use), else returns `REGISTRATION_REQUIRED` with a 30-minute signup token; `POST /api/auth/google/register` completes it with the normal profile fields and creates a verified account with **no password** (`password_hash` is nullable since V43; `User.hasPassword()`). Linking an *unverified* account drops its password, because nobody proved the inbox it was registered with (pre-hijack defence). The signup token is signed with a key derived from the JWT secret, never the session key, so it can't pass as a session. Google-only accounts get 401 `GOOGLE_SIGN_IN_REQUIRED` on password login and set a password through forgot-password.
- Authorities: `ROLE_USER`, `ROLE_DEALER` or `ROLE_CARRIER` (from `users.account_type`), `PLAN_<type>` (FREE/BASIC/PREMIUM/ENTERPRISE), `ROLE_ADMIN` (for emails in `security.admin-emails`).
- **Dealer product gate:** `SecurityConfig.DEALER_API` (`/api/dashboard`, `/api/cars`, `/api/analytics-configurations`, `/api/dealer`, `/api/market`, `/api/system`) needs `DEALER` or `ADMIN`, so carrier tokens get 403 there. `/api/carrier/**` is carrier only and `/api/transport/**` dealer only (method security). Details in `transport.md`.
- CORS allows all origins; credentials disabled.
- **Rate limit** (`RateLimitFilter`): a signed-in caller gets `app.rate-limit.user` requests a minute, counted by email; anyone else `app.rate-limit.ip` (20), counted by address, which is what guards login, registration and password reset. Past it: 429 `RATE_LIMIT_EXCEEDED`. The address comes from `ClientIp`, as do the IPs in the auth logs: behind nginx on loopback it is `CF-Connecting-IP` when nginx's `X-Real-IP` is a Cloudflare address, else `X-Real-IP`. Never read `X-Forwarded-For`: its first entry is whatever the client sent, so a client could take a fresh limit on every request. Cloudflare's ranges are listed in `ClientIp`; a range missing there only makes its clients share their edge's limit.

### Database

- PostgreSQL at port 5439 (non-standard) to avoid conflicts. Local DB name: `carliquidity`.
- Flyway manages schema. Migrations in `src/main/resources/db/migration/`, schema: `public`.
- `car_offers.prices` is a `JSONB` column storing a JSON array of price snapshots. Queries use `prices->-1->>'price'` for the latest price. `PriceHistoryJsonConverter` maps it.
- All analytics SQL lives in `CarOfferAnalyticsRepository` as `@Query` native queries with JPA projection interfaces in `adapter/out/persistence/projection/`.
- `car_offers.delisted_at` is the sell/delist date (set once by the scraper on the true→false flip, cleared on revive). All sold-side analytics window on it (90 days) with a ≥2-day lifetime guard; `updated_at` must never be used for day math — it is a generic audit column.
- Known data caveat: a "sold" row is really "delisted at its last asking price", and dealer delete-and-repost bumps make a large share of them fake sales (~38% of recent sold rows in prod data match a near-identical successor listing). A stats-level dedup was prototyped and deliberately **rejected** — without a full seller identity in `car_offers` you can't reliably tell "same car re-posted" from "similar car", and reposts are often the same offer revived. `car_offers.dealer_url` (V30) is the first piece of that identity, but it only covers marketplace dealers with a storefront and only rows whose detail page was parsed since V30 — revisit revive/repost tracking once its coverage is meaningful. Until then sold-side stats include this churn; `MarketPriceBandResolver` (shared by the consumer report and the dealer garage benchmark) is the only guard (see `.claude/rules/comparables.md`).
- Dealer identity columns on `car_offers` (V30) → `.claude/rules/dealer-garage.md`. `scrape_endpoints` (V21) → `.claude/rules/car-catalog.md`.
- **What `car_offers` keeps from a listing (V49, data minimisation):** the specs the analytics use, plus three flags read from the page's equipment lists: `all_wheel_drive` ("4x4"), `new_import` ("Нов внос") and `damaged` ("Катастрофирал" or "На части"). Damaged cars are left out of every price and days-to-sell statistic (`damaged IS NOT TRUE`, so NULL counts as intact) but counted by the dealer census and the repost check. The equipment lists (`car_extras`, 82% of the table), `vin`, `color`, `euro_standard`, `engine_size`, `category`, `produced` and `power_range` were emptied and are no longer mapped; a later migration drops them. Until the scraper that writes the flags is deployed, the nightly `extractListingFlagsBatch` (`DataStandardizationJob`) derives them for new rows and empties those columns again; it goes when they are dropped. After V49 has run in production, `VACUUM FULL car_offers;` by hand gives the space back (it locks the table while it runs).
- **Retention** (`DataRetentionJob`, 04:50 Sofia → `DataRetentionService`): reset and verification tokens 7 days after they expire; unverified accounts 30 days after registration, unless a CRM note, campaign, imported listing or transport row refers to them; the analytics query log after 24 months (the monthly totals stay); landing-page leads 12 months after their last request; transport trips and loads 24 months after their dates; the dealer cleared from listings delisted more than 24 months ago. They belong in the privacy policy's retention section (`apps/dealer/src/content/legal/privacy.ts`, §6, still TODO): change both together. **A new table that refers to `users` needs a line in `DataRetentionPersistenceAdapter.deleteUnverifiedAccounts`**: deleted with the account, or a reason to keep it.

### Caching

In-memory `ConcurrentMapCacheManager` (no TTL) with 2 caches on the raw-offer queries: `soldRawOffersV2` and `activeRawOffersV2`. Cache key: `CarOfferFilterQuery.cacheKey()` — a canonical string over all filter fields (never `hashCode()`). Both caches are cleared at the end of the nightly `DataStandardizationJob` (03:00) — without that, the sliding 90-day sold window and the standardization rewrites would stay invisible until redeploy.

## Cross-cutting invariants

Each is detailed in its rule file; these are the ones that bite from anywhere in the codebase.

- **Every `users` column goes through the `User` domain model and both `UserEntityMapper` directions**, or ordinary saves (every login) write it back as NULL (`users.md`).
- **Contracts with other apps — change both sides together:** `StorefrontUrls.normalize` ↔ scraper `normalize_storefront_url` (parsers.py, still in the `autolensio-scraper` repo); `StorefrontUrls.isStorefront` ↔ scraper `STOREFRONT_URL_PATTERN`; `app.legal-terms-version` ↔ dealer app `TERMS_VERSION` (`apps/dealer/src/lib/legal.ts`) ↔ carrier app `TERMS_VERSION` (`apps/carrier/src/lib/legal.ts`); `app.google.client-id` ↔ dealer app `VITE_GOOGLE_CLIENT_ID` (`apps/dealer/.env`, same OAuth client id); `SupportedCountries` ↔ carrier app `SUPPORTED_COUNTRIES` ↔ dealer app `TRANSPORT_COUNTRIES` (`apps/dealer/src/lib/transportLoads.ts`, pinned by its test); `TripResponse`, `TripStopResponse`, `TripContactResponse` ↔ dealer app `CarrierTrip`, `TripStop`, `TripContact` (`apps/dealer/src/lib/transportTrips.ts`; its test reads the records' components, so renaming one fails it); `app.carrier-frontend-url` + `/verify-email`, `/reset-password` ↔ the carrier app's routes. `apps/carrier/src/test/contracts.test.ts` checks the carrier side of these.
- **An owner-scoped lookup answers another owner's item exactly like a missing one**: `NotFoundException`, 404, the same message (`loadOwned` in `DealerCarService`, `ManageTripService`, `ManageLoadService`, `AnalyticsConfigurationService`). Never 401 or 403, on which both apps end the session, and nothing that tells which ids exist.
- **A client's mistake needs a 4xx in `GlobalExceptionHandler`.** Its catch-all answers 500 (Spring MVC's own exceptions keep their status), and every 500 is posted to the team chat (`team-chat.md`).
- **A new dealer-product path goes into `SecurityConfig.DEALER_API`**, or carrier accounts can call it (`transport.md`).
- **One statistics path.** The consumer report and the garage benchmark both use `ComparableSliceResolver` / `MarketPriceBandResolver` / `MarketAgingResolver`; never compute a second band or aging verdict elsewhere (`comparables.md`).
- **`trackQuery()` is only for user-initiated model queries.** Garage benchmarks, МВР registrations and market signals are not metered (`analytics-stats.md`).
- **МВР first registrations are never "sales"**, and are model level only — never mixed into a generation's scraped stats (`govdata.md`).
- **`app.lifecycle.enabled=false` (env `LIFECYCLE_EMAILS_ENABLED`) on any machine whose DB holds real users**, e.g. a local copy of prod (`email.md`).
- **Keep the trace when work leaves the request thread:** new worker pools come from `TracedExecutors`, new HTTP clients from `OutboundHttpClients`. Never log a query string; verification, reset and unsubscribe tokens travel there (`observability.md`).
- **Deploy order on schema changes:** analytics (Flyway) first, scraper second.

## Key configuration

All runtime knobs in `src/main/resources/application.yml`. Environment variable overrides: `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`. JWT secret via `app.jwt.secret` (must be ≥32 chars in production). `app.frontend-url` is the dealer app and `app.carrier-frontend-url` (env `APP_CARRIER_FRONTEND_URL`, default `https://tovar.autolensio.com`) the carrier app; `AppProperties.frontendUrlFor(user)` picks the one an email link should open. Admin emails via `security.admin-emails` list. `app.notifications.new-registration-recipients` (env `NEW_REGISTRATION_RECIPIENTS`, comma-separated) is the internal team list alerted on every registration by `RegistrationNotificationSender` — separate from `security.admin-emails`, which grants `ROLE_ADMIN`. `app.telegram.bot-token` / `app.telegram.chat-id` (env `TELEGRAM_BOT_TOKEN`, `TELEGRAM_CHAT_ID`) are the team's Telegram group: every morning `TeamDigestJob` posts yesterday's registrations and the new accounts nobody has contacted (each with a "✅ Потърсен" button that logs the call in the CRM), every Monday `TeamStatsJob` posts last week's numbers, `TeamAlertService` posts failed cron jobs, 5xx responses and a scraper that is down or stale, and `/version` and `/stats` in the chat report what each app runs and the last seven days; both empty (the default) = nothing is posted (`team-chat.md`).

Subsystem knobs are documented with their subsystem: `app.scraper.*` (`scraper.md`), `app.mail.*` / `app.lifecycle.*` (`email.md`), `app.govdata.*` (`govdata.md`), `app.market-signals.*` / `analytics.market-signals.*` (`market-signals.md`), `analytics.usage.*` (`analytics-stats.md`), `analytics.garage.*` / `analytics.aging.*` (`dealer-garage.md`, `comparables.md`).

Production overrides in `application-prod.yml` — the placeholder `<HOST>/<PORT>/<DB_NAME>` values must be replaced before deploying. **`app.scraper.base-url` defaults to `localhost:8080`; it must point at the real scraper wherever this API is deployed, or manual runs will 502.**

## REST API (port 8081)

| Controller | Path prefix | Auth |
|---|---|---|
| `AuthController` | `/api/auth` | Public |
| `DashboardController` | `/api/dashboard` | Required |
| `CarModelAnalyticsController` | `/api/cars` | Required |
| `AnalyticsConfigurationController` | `/api/analytics-configurations` | Required |
| `CarGenerationController` | `/api/v1/car-generations` | Required (`GET` is public and role-aware — `car-catalog.md`) |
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
| `GovDataAdminController` | `/api/admin/govdata` | Admin only |
| `MarketRegistrationController` | `/api/market/registrations` | Required |
| `MarketSignalController` | `/api/market/signals` | Required |
| `MarketSignalAdminController` | `/api/admin/market-signals` | Admin only |
| `SystemStateController` | `/api/system` | Required |
| `UserProfileController` | `/api/users` | Required (`/all` is admin only) |
| `EmailTrackingController` | `/api/public/email-tracking` | Public (tracking pixel) |
| `ConsumerReportController` | `/api/public/consumer-reports` | Public (landing-page lead form) |
| `EmailPreferencesController` | `/api/public/email-preferences` | Public (unsubscribe-token link) |
| `CarrierTripController` | `/api/carrier/trips` | Carrier only (own trips; `PATCH /{id}/free-spots`, `PATCH /{id}/active` pauses) |
| `CarrierProfileController` | `/api/carrier/profile` | Carrier only |
| `TransportSearchController` | `/api/transport/trips` | Dealer only (search, `from`/`to` optional; `POST /{id}/contact`) |
| `DealerLoadController` | `/api/transport/loads` | Dealer only (own loads with `matchingTripIds`; `POST /{id}/close`; `GET /{id}/trips`, the trips that fit) |
| `CarrierLoadController` | `/api/carrier/loads` | Carrier only (`?scope=routes`, the default: loads that fit the carrier's trips; `?scope=all`: every open load; `POST /{id}/contact`) |
| `AdminCarrierController` | `/api/admin/carriers` | Admin only (`PATCH /{userId}/verified`) |

## Subsystem rules (`.claude/rules/`)

| File | Covers |
|---|---|
| `analytics-stats.md` | `ConfigStatsFactory` / `staleSharePct`, subscription quotas, metering vs. enforcement |
| `comparables.md` | `ComparableSliceResolver` ladder, `MarketPriceBandResolver`, `MarketAgingResolver`, consumer valuation report |
| `dealer-garage.md` | Dealer identity on `car_offers`, manual inventory, storefront import (reserved cars, partial scans, link at registration), garage benchmark |
| `admin-dealer-views.md` | `/api/admin/dealers` analytics and market census, repost-rate diagnostic, admin user listing |
| `car-catalog.md` | Role-aware car-generations catalog, activation/images, model onboarding, `scrape_endpoints` |
| `scraper.md` | `ScraperHttpAdapter`, run lock and `MAY_SKIP_NIGHTLY`, `app.scraper.*` |
| `govdata.md` | МВР first registrations and Eurostat: ingest, flows, aliases, backfill |
| `market-signals.md` | Пазарни сигнали: supply cover, liquidity, gating, run history, re-validation |
| `crm.md` | Admin CRM notes and "last contacted" |
| `team-chat.md` | The team's Telegram chat: deploy notices (GitHub Actions), the morning registrations digest and its "Потърсен" buttons, weekly stats and `/stats`, failure alerts (jobs, 5xx, scraper), `/version` and how apps stamp their version, keeping the bot token out of logs |
| `email.md` | Consent and terms, campaigns, unsubscribe, email layout/voice/categories, lifecycle emails |
| `users.md` | `users` ↔ `User` model mapping invariant |
| `transport.md` | Carrier accounts and the role gate, trips and stops, loads and trip matching, dealer route search, contact reveals, carrier email links |
| `observability.md` | Trace ids, request log, job and outbound-call logging, keeping the trace across threads |
