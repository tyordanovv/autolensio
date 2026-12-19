---
paths:
  - "services/api/**/service/analytics/**"
  - "services/api/**/SoldCarAnalytics*"
  - "services/api/**/ConfigStats*"
  - "services/api/**/ModelAnalytics*"
  - "services/api/**/CarModelAnalytics*"
  - "services/api/**/CarOfferAnalyticsRepository*"
  - "services/api/**/UsageTracking*"
  - "services/api/**/*UsageLimit*"
  - "services/api/**/UserSubscriptionPlan*"
---

# Per-slice stats and subscription enforcement

## Stats blocks (`ConfigStatsFactory`)

`ModelAnalyticsQueryService` fetches raw sold + active offers once, then `SoldCarAnalyticsCalculator` derives all per-slice stats in Java. Every stats block is built through `ConfigStatsFactory`, which applies the confidence policy and the RED⇒null gating (see CHANGES.md). It also carries `staleSharePct` — the share of listings that are **still up** and have been live past `analytics.aging.stale-after-days` (90) — gated on `activeCount` alone rather than on either confidence enum, since both of those are driven by `soldCount` while this is measured purely on the active side. Keep it out of the `dts*` fields: those describe cars that sold, and pooling a censored observation into them would inflate the number every surface quotes as "how long this takes to sell". The window is **absolute, not a percentile**: a share defined by the slice's own p75 is 25% for every slice by construction and says nothing, while 90 days separates real models hard (0% of Mazda CX-30 listings vs 85% of Honda Civic 11th Gen).

**Damaged listings never reach these blocks.** Every sold, active and dashboard query in `CarOfferAnalyticsRepository` filters `damaged IS NOT TRUE` (V49: "Катастрофирал" or "На части" in the listing's equipment lists; NULL, not parsed, counts as intact), and so does the market-signals stream (`MarketListingPersistenceAdapter`). The dealer census and the repost check count them: they are about dealers and listings, not prices.

## Subscription enforcement

`UsageTrackingService.canUserQuery()` checks per-plan monthly quotas before each analytics query, and `trackQuery()` records the query afterwards (an audit row in `user_analytics_usage` + counters in `user_usage_limits`). FREE: 5 models / 50 queries; BASIC: 20 models / 500; PREMIUM: 100 models / unlimited; ENTERPRISE: unlimited.

**Metering and enforcement are separate switches.** `analytics.usage.enforce-quota` (env `USAGE_ENFORCE_QUOTA`) decides whether an over-quota request is actually rejected, and it is **off**: nothing writes `user_subscription_plans`, so every user resolves to FREE by fallback, and enforcing 5 models/month would lock out pilot dealers with no paid tier to move to. While off, an over-quota query is served and logged at INFO ("would have exceeded") — that log is the demand signal for pricing the paid tiers. Turn it on together with billing. Tracking runs only after a query succeeds (a failed query must not count against the user) and is failure-isolated: a tracking error is logged at ERROR and never breaks the response — deliberately loud, because with enforcement on a silently failing tracker would hand out unlimited usage.
