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
- **`application/`** — Use case implementations, DTOs (commands, views, queries), mappers. `ModelAnalyticsQueryService` fetches raw sold + active offers once, then `SoldCarAnalyticsCalculator` derives all per-slice stats in Java. Every stats block is built through `ConfigStatsFactory`, which applies the confidence policy and the RED⇒null gating (see CHANGES.md).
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
- `scrape_endpoints` (V21) replaces the scraper's old `endpoints.txt` file — one row per (url, make, model) the scraper polls. Managed via `ScrapeEndpointController` (`/api/admin/scrape-endpoints`, admin only); the scraper reads it directly (`PostgresDB.fetch_scrape_endpoints()` in the scraper repo). Kept as a separate table from `car_generations` rather than merged into it — the two have different cardinality (one scrape URL per model vs. one row per generation), so merging would mean duplicating the URL across every generation row of a multi-generation model.

### Subscription enforcement

`UsageTrackingService.canUserQuery()` enforces per-plan monthly quotas before each analytics query. FREE: 5 models / 50 queries; BASIC: 20 models / 500; PREMIUM: 100 models / unlimited; ENTERPRISE: unlimited.

### Caching

In-memory `ConcurrentMapCacheManager` (no TTL) with 2 caches on the raw-offer queries: `soldRawOffersV2` and `activeRawOffersV2`. Cache key: `CarOfferFilterQuery.cacheKey()` — a canonical string over all filter fields (never `hashCode()`).

## Key configuration

All runtime knobs in `src/main/resources/application.yml`. Environment variable overrides: `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`. JWT secret via `app.jwt.secret` (must be ≥32 chars in production). Admin emails via `security.admin-emails` list. `app.notifications.new-registration-recipients` (env `NEW_REGISTRATION_RECIPIENTS`, comma-separated) is the internal team list alerted on every registration by `RegistrationNotificationSender` — separate from `security.admin-emails`, which grants `ROLE_ADMIN`.

Production overrides in `application-prod.yml` — the placeholder `<HOST>/<PORT>/<DB_NAME>` values must be replaced before deploying.

## REST API (port 8081)

| Controller | Path prefix | Auth |
|---|---|---|
| `AuthController` | `/api/auth` | Public |
| `DashboardController` | `/api/dashboard` | Required |
| `CarModelAnalyticsController` | `/api/cars` | Required |
| `AnalyticsConfigurationController` | `/api/analytics-configurations` | Required |
| `CarGenerationController` | `/api/v1/car-generations` | Required |
| `AdminEmailController` | `/api/admin/emails` | Admin only |
| `ScrapeEndpointController` | `/api/admin/scrape-endpoints` | Admin only |
| `CarModelAdminController` | `/api/admin/car-models` | Admin only |
| `EmailTrackingController` | `/api/public/email-tracking` | Public (tracking pixel) |
| `ConsumerReportController` | `/api/public/consumer-reports` | Public (landing-page lead form) |

`GET /api/v1/car-generations` is also public (the landing-page form builds its selects from it) and is **role-aware**: anonymous/normal callers get only `is_active = true` generations, while an admin (valid JWT with `ROLE_ADMIN`) also gets deactivated ones — the controller inspects the injected `Authentication` and passes `includeInactive` into `FetchCarGenerationsUseCase.fetchAll(boolean)`. Each generation carries an `active` flag. `PATCH /api/v1/car-generations/active` (admin only, `CarGenerationStatusService`) flips `car_generations.is_active` for one generation identified by its natural key `(make, model, generationName)`; deactivating only hides it from the public catalog, it deletes nothing. All other `CarGenerationController` behavior needs auth context as before. `POST /api/admin/car-models` (`CarModelAdminController` → `CarModelOnboardingService`) onboards a model in one transaction: it creates the scrape endpoint **and** its `car_generations` rows together (so the scraper never has an endpoint with no matching generation), snapping `make`/`model` to the casing already in `car_generations` — for a genuinely new make the trimmed input becomes canonical (no auto-title-casing, so `BMW`/`VW` stay intact). This is the drift-safe write path; direct DB inserts still bypass it, so `car_generations` casing is only guaranteed for models added here. Editing/deleting individual endpoints stays on `ScrapeEndpointController`. Consumer valuation flow (`/sell` and `/buy`): `ConsumerValuationService` stores the lead in `consumer_leads` (PK `email` + `intent`, 15-min per-email-per-intent resend cooldown) and emails a report via `ConsumerReportEmailTemplates` — same numbers, intent-specific copy (logo from `app.mail.logo-url`, text header when unset).
