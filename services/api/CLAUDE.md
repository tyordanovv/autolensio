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

Tests use Testcontainers for integration tests (`CarOfferRepositoryIT`) — no manual DB setup needed for those.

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

- Stateless JWT auth, HMAC-SHA. Token has a 24-hour expiry by default (`app.jwt.expiration`, 86400000 ms).
- Public endpoints: `/api/auth/**`, `GET /api/public/email-tracking/**` (email open-tracking pixel), `POST /api/public/email-tracking/*/click` (email click beacon), `/api/public/email-preferences` + `POST .../unsubscribe` (token-based preferences and RFC 8058 one-click unsubscribe), `POST /api/public/consumer-reports/**`, `GET /api/v1/car-generations`, `/actuator/health`, `OPTIONS /**`.
- Every authenticated request also touches `users.last_seen_at` through `UserActivityService` (in-memory throttle, at most one targeted UPDATE per user per hour). That is the activity field; `last_login_at` only moves on an explicit login.
- Every request validates JWT and reloads `CustomUserDetails` (user + plan from DB).
- **Google sign-in** (`GoogleSignInService`): `POST /api/auth/google` takes a Google Identity Services ID token, verified locally by `GoogleIdTokenVerifierAdapter` (Google's JWKS through `OutboundHttpClients`, audience = `app.google.client-id`, env `GOOGLE_CLIENT_ID`; empty = off, 503). It matches `users.google_subject` first, then email case-insensitively (linking on first use), else returns `REGISTRATION_REQUIRED` with a 30-minute signup token; `POST /api/auth/google/register` completes it with the normal profile fields and creates a verified account with **no password** (`password_hash` is nullable since V43; `User.hasPassword()`). Linking an *unverified* account drops its password, because nobody proved the inbox it was registered with (pre-hijack defence). The signup token is signed with a key derived from the JWT secret, never the session key, so it can't pass as a session. Google-only accounts get 401 `GOOGLE_SIGN_IN_REQUIRED` on password login and set a password through forgot-password.
- Authorities: `ROLE_USER`, `PLAN_<type>` (FREE/BASIC/PREMIUM/ENTERPRISE), `ROLE_ADMIN` (for emails in `security.admin-emails`).
- CORS allows all origins; credentials disabled.

### Database

- PostgreSQL at port 5439 (non-standard) to avoid conflicts. Local DB name: `carliquidity`.
- Flyway manages schema. Migrations in `src/main/resources/db/migration/`, schema: `public`.
- `car_offers.prices` is a `JSONB` column storing a JSON array of price snapshots. Queries use `prices->-1->>'price'` for the latest price. Two custom JPA converters handle JSONB: `JsonMapConverter` and `PriceHistoryJsonConverter`.
- All analytics SQL lives in `CarOfferAnalyticsRepository` as `@Query` native queries with JPA projection interfaces in `adapter/out/persistence/projection/`.
- `car_offers.delisted_at` is the sell/delist date (set once by the scraper on the true→false flip, cleared on revive). All sold-side analytics window on it (90 days) with a ≥2-day lifetime guard; `updated_at` must never be used for day math — it is a generic audit column.
- Known data caveat: a "sold" row is really "delisted at its last asking price", and dealer delete-and-repost bumps make a large share of them fake sales (~38% of recent sold rows in prod data match a near-identical successor listing). A stats-level dedup was prototyped and deliberately **rejected** — without a full seller identity in `car_offers` you can't reliably tell "same car re-posted" from "similar car", and reposts are often the same offer revived. `car_offers.dealer_url` (V30) is the first piece of that identity, but it only covers marketplace dealers with a storefront and only rows whose detail page was parsed since V30 — revisit revive/repost tracking once its coverage is meaningful. Until then sold-side stats include this churn; `MarketPriceBandResolver` (shared by the consumer report and the dealer garage benchmark) is the only guard (see `.claude/rules/comparables.md`).
- Dealer identity columns on `car_offers` (V30) → `.claude/rules/dealer-garage.md`. `scrape_endpoints` (V21) → `.claude/rules/car-catalog.md`.

### Caching

In-memory `ConcurrentMapCacheManager` (no TTL) with 2 caches on the raw-offer queries: `soldRawOffersV2` and `activeRawOffersV2`. Cache key: `CarOfferFilterQuery.cacheKey()` — a canonical string over all filter fields (never `hashCode()`). Both caches are cleared at the end of the nightly `DataStandardizationJob` (03:00) — without that, the sliding 90-day sold window and the standardization rewrites would stay invisible until redeploy.

## Cross-cutting invariants

Each is detailed in its rule file; these are the ones that bite from anywhere in the codebase.

- **Every `users` column goes through the `User` domain model and both `UserEntityMapper` directions**, or ordinary saves (every login) write it back as NULL (`users.md`).
- **Contracts with other apps — change both sides together:** `StorefrontUrls.normalize` ↔ scraper `normalize_storefront_url` (parsers.py, still in the `autolensio-scraper` repo); `StorefrontUrls.isStorefront` ↔ scraper `STOREFRONT_URL_PATTERN`; `app.legal-terms-version` ↔ dealer app `TERMS_VERSION` (`apps/dealer/src/lib/legal.ts`); `app.google.client-id` ↔ dealer app `VITE_GOOGLE_CLIENT_ID` (`apps/dealer/.env`, same OAuth client id).
- **One statistics path.** The consumer report and the garage benchmark both use `ComparableSliceResolver` / `MarketPriceBandResolver` / `MarketAgingResolver`; never compute a second band or aging verdict elsewhere (`comparables.md`).
- **`trackQuery()` is only for user-initiated model queries.** Garage benchmarks, МВР registrations and market signals are not metered (`analytics-stats.md`).
- **МВР first registrations are never "sales"**, and are model level only — never mixed into a generation's scraped stats (`govdata.md`).
- **`app.lifecycle.enabled=false` (env `LIFECYCLE_EMAILS_ENABLED`) on any machine whose DB holds real users**, e.g. a local copy of prod (`email.md`).
- **Keep the trace when work leaves the request thread:** new worker pools come from `TracedExecutors`, new HTTP clients from `OutboundHttpClients`. Never log a query string; verification, reset and unsubscribe tokens travel there (`observability.md`).
- **Deploy order on schema changes:** analytics (Flyway) first, scraper second.

## Key configuration

All runtime knobs in `src/main/resources/application.yml`. Environment variable overrides: `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`. JWT secret via `app.jwt.secret` (must be ≥32 chars in production). Admin emails via `security.admin-emails` list. `app.notifications.new-registration-recipients` (env `NEW_REGISTRATION_RECIPIENTS`, comma-separated) is the internal team list alerted on every registration by `RegistrationNotificationSender` — separate from `security.admin-emails`, which grants `ROLE_ADMIN`.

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
| `email.md` | Consent and terms, campaigns, unsubscribe, email layout/voice/categories, lifecycle emails |
| `users.md` | `users` ↔ `User` model mapping invariant |
| `observability.md` | Trace ids, request log, job and outbound-call logging, keeping the trace across threads |
