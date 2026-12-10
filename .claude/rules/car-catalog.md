---
paths:
  - "services/api/**/*CarGeneration*"
  - "services/api/**/CarModelAdmin*"
  - "services/api/**/CarModelOnboarding*"
  - "services/api/**/OnboardCarModel*"
  - "services/api/**/AddCarGenerations*"
  - "services/api/**/CarModelView*"
  - "services/api/**/CarModelResponse*"
  - "services/api/**/*ScrapeEndpoint*"
  - "services/api/**/db/migration/V21__*"
  - "services/api/**/db/migration/V25__*"
---

# Car catalog and scrape endpoints

`scrape_endpoints` (V21) replaces the scraper's old `endpoints.txt` file — one row per (url, make, model) the scraper polls. Managed via `ScrapeEndpointController` (`/api/admin/scrape-endpoints`, admin only); the scraper reads it directly (`PostgresDB.fetch_scrape_endpoints()` in the scraper repo). Kept as a separate table from `car_generations` rather than merged into it — the two have different cardinality (one scrape URL per model vs. one row per generation), so merging would mean duplicating the URL across every generation row of a multi-generation model.

`GET /api/v1/car-generations` is also public (the landing-page form builds its selects from it) and is **role-aware**: anonymous/normal callers get only `is_active = true` generations, while an admin (valid JWT with `ROLE_ADMIN`) also gets deactivated ones — the controller inspects the injected `Authentication` and passes `includeInactive` into `FetchCarGenerationsUseCase.fetchAll(boolean)`. Each generation carries an `active` flag and a nullable `imageUrl` (`car_generations.image_url`, V25) — an externally hosted display photo the dashboard shows for the selected car; the frontend falls back to any generation of the same model that has one, and renders nothing when none do, so per-model images just mean setting one URL per model. `PATCH /api/v1/car-generations/active` (admin only, `CarGenerationStatusService`) flips `car_generations.is_active` for one generation identified by its natural key `(make, model, generationName)`; deactivating only hides it from the public catalog, it deletes nothing. `PATCH /api/v1/car-generations/image` (admin only, `CarGenerationImageService`) sets or clears (`imageUrl` null/blank) the photo the same way; onboarding can also set it via an optional `imageUrl` per generation in `POST /api/admin/car-models`. All other `CarGenerationController` behavior needs auth context as before. `POST /api/admin/car-models` (`CarModelAdminController` → `CarModelOnboardingService`) onboards a model in one transaction: it creates the scrape endpoint **and** its `car_generations` rows together (so the scraper never has an endpoint with no matching generation), snapping `make`/`model` to the casing already in `car_generations` — for a genuinely new make the trimmed input becomes canonical (no auto-title-casing, so `BMW`/`VW` stay intact). This is the drift-safe write path; direct DB inserts still bypass it, so `car_generations` casing is only guaranteed for models added here. Editing/deleting individual endpoints stays on `ScrapeEndpointController`.
