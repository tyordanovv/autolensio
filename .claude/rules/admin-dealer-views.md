---
paths:
  - "services/api/**/DealerAnalytics*"
  - "services/api/**/DealerMarket*"
  - "services/api/**/DealerIdentity*"
  - "services/api/**/DealerSearch*"
  - "services/api/**/DataQuality*"
  - "services/api/**/RepostRate*"
  - "services/api/**/UserCountProjection*"
  - "services/api/**/UserAnalyticsUsage*"
  - "services/api/**/UserProfileController*"
  - "services/api/**/GetUserProfileService*"
  - "services/api/**/UserProfileResponse*"
---

# Admin dealer views

`DealerAnalyticsAdminController` (`/api/admin/dealers`, `DealerAnalyticsAdminService`) answers "what has each dealer saved and searched". `GET /api/admin/dealers` lists every user with `active` (`users.is_active` — false until email verification flips it) and their `savedConfigurations`/`totalSearches` counts; the counts come from two `GROUP BY` queries (`countGroupedByUserId`, `countSearchesGroupedByUserId`) joined in Java against `UserQueryPort.findAll()`, so the list stays 3 queries regardless of dealer count rather than N+1. `GET /api/admin/dealers/{userId}/analytics?month=YYYY-MM` is the drill-down: saved configurations reuse `ConfigurationResponse` (identical to what the dealer sees on their own `/api/analytics-configurations`), and `searches` aggregates `user_analytics_usage` into one row per make/model/generation with `searchCount` + `lastQueriedAt`, newest first. `month` is optional and defaults to all time; it is a `YearMonth` bound with `@DateTimeFormat(pattern = "yyyy-MM")`, so a bad value 400s via the existing `MethodArgumentTypeMismatchException` handler. The month and all-time variants are **two separate `@Query` methods** rather than one `:month IS NULL OR ...` query — the null-parameter form leans on Hibernate type inference that can fail at runtime, and separate queries both hit `idx_user_month` cleanly. Note `user_analytics_usage` exists for quota enforcement (`UsageTrackingService`), so it records every query — these admin reads are the only thing that surfaces it as history. `GET /api/admin/dealers/market` (`DealerMarketCensusService`) is the other direction — the dealer market as the **scraper** sees it rather than as `users` sees it: `dealer_url` coverage as a share of all offers and of active ones, the distinct storefront count, how many are already claimed by an account, and one row per storefront (live inventory, 90-day sold count on the standard sold-side rules, `registered` flag) largest first. `registered = false` is the outbound list. Coverage is the point of the endpoint, not a footnote: `dealer_url` is NULL for private sellers and for anything not re-parsed since V30, so this ratio gates every per-dealer feature. Both this and the coverage query use an `EXISTS` subquery against `users.storefront_url` rather than a join — that column is deliberately not unique, and joining would double-count offers whenever two accounts claim one storefront.

`DataQualityAdminController` (`/api/admin/data-quality`, `DataQualityService`) puts a number on the delete-and-repost caveat that the ≥2-day lifetime guard only approximates. `GET /repost-rate?windowDays=90` counts sold rows whose near-identical twin appears within `analytics.repost-detection.max-gap-days` of the delist date, at a similar odometer (`km-tolerance`) and price (`price-pct`). It reports **two numbers that must not be summed**: `specMatchedPct` (spec+price only — an upper bound, since it also matches a genuinely similar car) and `dealerMatchedPct` (the same conditions **plus** the same `dealer_url` — a lower bound, since dealer identity is only parsed for some rows). `dealerMatched` is deliberately a strict subset of `specMatched` so the pair brackets the real rate instead of merely overlapping; quote them together or not at all. It is a self-join over the sold window with no supporting index — a diagnostic to run off-peak, never a dashboard widget. Nothing filters on it yet; it exists to size the problem before the guard is replaced.

The full admin user listing (with email, unlike the dealer-analytics view above) is `GET /api/users/all` (`UserProfileController` → `GetUserProfileService`), which reuses the same `UserProfileResponse` returned by a dealer's own `GET /api/users/me`. Both it and `DealerIdentity` (the `/api/admin/dealers` views) carry `phone` — `users.phone` from registration, null for accounts that never gave one and for every account created before V23.
