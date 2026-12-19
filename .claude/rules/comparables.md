---
paths:
  - "services/api/**/comparables/**"
  - "services/api/**/MarketAging*"
  - "services/api/**/MarketPriceBand*"
  - "services/api/**/GarageBenchmark*"
  - "services/api/**/ConsumerValuation*"
  - "services/api/**/ConsumerReport*"
  - "services/api/**/ConsumerLead*"
---

# Shared comparables (`application/comparables/`) and the consumer report

`ComparableSliceResolver` finds the tightest slice of the market that still says something usable about **one specific car**, over an explicit ladder: PS-banded spec → spec without PS → year-widened spec (clamped to the generation's production years) → whole generation. First rung with a non-RED price confidence wins, and rungs are evaluated lazily so a well-covered spec never runs the wider queries. Kilometers deliberately outweigh year — the km window never widens on the way down, only the year does. High mileage compares in buckets (250–300k, 300k+) instead of a symmetric ±25k window. Gearbox is deliberately **not** a ladder dimension: narrowing on it as well empties most slices without changing the answer as much as km and year do.

`MarketPriceBandResolver` turns one slice's raw prices into the displayed p25/median/p75, trusting sold prices only when the sample is big enough **and** their median doesn't exceed the same slice's asking median (cars don't sell above ask, so sold-above-asking marks relist contamination); otherwise the band anchors on active asking prices reduced by the negotiation discount and reports `LISTING_ANCHORED` so every surface can say so.

`MarketAgingResolver` answers the other half — "has this car sat too long" — by ranking its `daysListed` against the slice's **live** listing ages (`ActiveCarRaw.daysListed`, selected in `findActiveOffers`), never against sold days-to-sell. That choice is load-bearing and was measured, not assumed: sold days-to-sell cannot see cars that never sold, so on prod data a per-model sold-p75 threshold flagged **44.3%** of live inventory and a flat 90-day cut **46.3%** — a warning that fires on half the market. Percentile cuts on the live pool are self-calibrating instead (`analytics.aging.{slow,stuck}-percentile` = p75/p90, so a quarter and a tenth of *every* slice). It reports `agePercentile` plus a `FRESH`/`NORMAL`/`SLOW`/`STUCK` verdict, and `UNKNOWN` rather than a guess below `min-sample-size` live comparables.

**Do not add a price or km sub-bucket to the aging grain.** Per-model normalization is the whole effect — live p75 age runs 28 days (Mitsubishi ASX) to 286 (Tesla Model 3), and a global cut flags between 0% and 76% of a model depending on which model — but everything below model level was tested against a placebo that resplits the same model at random into the same number of groups, and barely beat it: price quartile shifted age percentiles 3.37 points vs. the placebo's 2.53 (flip rate 2.88% vs 1.95%), generation 2.04 vs 1.65 (1.64% vs 1.18%). Km does not separate at all (median days-to-sell 47/46/46/48/44/42 across <50k…250k+). Roughly three quarters of the apparent bucket effect is small-sample jitter, bought by quartering the sample — so the resolver takes whatever rung the ladder accepted and falls back to the whole generation when it is thin, rather than partitioning further.

All three live outside `application.service.*` on purpose — they are shared by the `consumer` and `car` modules, and the ArchUnit slices rule keeps those modules from depending on each other. `ComparableSlice` carries its `CarOfferFilterQuery` out of the resolver deliberately: callers need to reproduce the exact scope elsewhere (a deep link, an email's scope note), and rebuilding it from the scope enum alone would drift.

## Consumer valuation flow (`/sell` and `/buy`)

`ConsumerValuationService` stores the lead in `consumer_leads` (PK `email` + `intent`, 15-min per-email-per-intent resend cooldown) and emails a report via `ConsumerReportEmailTemplates` — same numbers, intent-specific copy (logo from `app.mail.logo-url`, text header when unset). The report's slice comes from the shared `ComparableSliceResolver` and its band from `MarketPriceBandResolver` (both in `application/comparables/`, above) — the same two components the dealer garage benchmark uses (`.claude/rules/dealer-garage.md`), so the two surfaces cannot quote different numbers for the same car. At most one scope note + one caution note per email.

No phone number is asked for or kept (dropped in V51; `ConsumerValuationRequest` ignores unknown fields because older landing pages still send one), and `DataRetentionJob` deletes a lead 12 months after its last request.
