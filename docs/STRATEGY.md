# Autolensio — Service & Monetization Strategy + Phased Build Plan

> Status: Phase 0 in progress. Census measured 2026-08-04 (§1.1). Repost rate still unrun.
> Everything in §4 is a proposal to validate, not a commitment.

## 1.1 Measured: dealer market census, 2026-08-04 (production)

`GET /api/admin/dealers/market?limit=200`, first real execution of the query.

| | |
|---|---|
| Total offers | 113,833 |
| Active offers | 43,421 |
| Offers carrying a `dealer_url` | **645 (1%)** |
| Active offers carrying one | 615 (1%) |
| Distinct storefronts visible | **450** |
| Storefronts claimed by an account | **0** |

Of the 200 largest storefronts: **2** have ≥10 active listings, 12 have ≥5, and **108 have
exactly one**. The 200 together account for 375 active offers — an average of 1.4 cars per
dealer.

**Read this as: we can see who many dealers are, but almost none of what they have.**
`dealer_url` is only parsed on detail pages fetched since V30, so coverage reflects recent
scrape activity, not the market. Two consequences that change the plan:

- **The Phase 1 storefront auto-match fails its gate.** Matching a registered dealer to their
  storefront by name needs their listings to carry a `dealer_url`; at 1% they almost never do.
  Keep the manual "paste your storefront URL" flow — it scans live through the scraper and
  never depended on this column.
- **The outbound scorecard ("your 34 cars are mispriced") is not possible yet** — we would be
  describing 1 of their 40 cars. What *is* possible: 450 real dealership names, cities and
  storefront URLs, none of them customers. That is a genuine prospect list today, just not a
  personalised one.

**The unlock is a scraper-side backfill**: re-fetch detail pages for the ~43k active offers so
`dealer_url` is populated for inventory that already exists, instead of waiting for natural
listing churn. Until that runs, treat every per-dealer feature as blocked and re-measure after.

`soldLast90d` is 0 for nearly every storefront (20 across the top 200) for the same reason —
rows delisted before V30 never got a dealer identity, so dealer-level turnover is not yet
measurable at all.

## Context

Autolensio is pre-revenue. The landing page (`market-insights-hub`) offers consumers a free
valuation report on `/prodavam` (sell) and `/kupuvam` (buy); the dealer dashboard
(`login-anchor`) offers market analytics; the API (`autolendio-analytics`) computes
days-to-sell and price bands from ~98k scraped mobile.bg listings. ~20 dealers have
registered. The mobile.bg storefront import — the newest and most expensive feature built —
**has never been used by a single dealer**.

The ask: map the full business model, propose ways to serve dealers / buyers / sellers, and
lay out how to monetize — across dealer SaaS, consumer→dealer lead gen, promoted partner
listings, data products, VIN history, and car transport / empty legs.

The intended outcome of this plan: a sequenced path from "free pilot nobody uses" to a
paid product, with each phase gated on evidence rather than on building more surface area.

---

## 1. What you actually own (the honest asset inventory)

| Asset | State | Commercial weight |
|---|---|---|
| ~98k mobile.bg listings, 25 makes / 128 models, 128 scrape endpoints | Live, nightly | Table stakes — scraping is copyable |
| **`car_offers.delisted_at`** — true delist date, set once on the sale flip | Live | **The moat.** Nobody else in BG can compute days-to-sell |
| **`car_offers.prices` JSONB** — *full price-change history per listing* | Live, **only the last element is ever read** | **Biggest unmined asset.** See §3.1 |
| `car_generations` — 342-row hand-curated generation taxonomy | Live | Real moat. Maps noisy listings → canonical spec |
| `car_offers.dealer_url` / `dealer_name` / `dealer_location` (V30) | Live, **1% coverage — measured, see §1.1** | 450 named dealerships = a prospect list today; per-dealer analytics blocked until a backfill |
| `consumer_leads` (email+intent PK, full spec, request_count) | Live since V22 | The lead-gen asset. Volume unmeasured |
| `dealer_imported_offers` + `purchase_price` | Built, **0 users** | Dead weight until §4 gives it a payoff |
| `dealer_cars.purchase_price` ("landed cost incl. duty/VAT/transport") | Captured, **no margin math anywhere** | One query from being the thing dealers care about |
| `car_offers.vin` | Column exists, **used in zero code paths** | Free option on the VIN-history line (§4.4) |
| Best-seller campaign engine (`BestSellerCampaignService`, fastest-mover / long-stayer SQL) | Built, scheduled monthly | 60% of a public market report already exists |

**What does not exist at all:** any payment provider (zero hits for stripe/paddle/billing/
invoice/checkout), any path that creates a `user_subscription_plans` row (everyone is FREE
by fallback), any plan-gated feature (`hasPremiumAccess()` is defined and never used), and
any usage metering — `UsageTrackingService.trackQuery()` is written but **called from
nowhere**, so `user_analytics_usage` and `user_usage_limits` are permanently empty.

---

## 2. Diagnosis: what is actually blocking revenue

It is not the absence of a payment button. Three things, in order:

**(a) You are flying blind.** With `trackQuery()` never invoked you cannot answer "did any
of the 20 dealers come back a second time?". Every pricing, packaging, and roadmap decision
below is a guess until this is fixed. It is roughly a one-day change.

**(b) The product is a research tool, not an operations tool.** A dealer must decide to open
it, pick a model, and read percentiles. Dealers don't have a research habit — they have an
inventory that is aging and capital that is tied up. Nothing in the product currently starts
from *their cars*. That is exactly why the storefront import has zero uptake: it asks for
work up front and returns a list, not a verdict. The single highest-leverage change in this
whole document is inverting that (Phase 1).

**(c) The core claim has a data-quality hole you already documented.** ~38% of "sold" rows
are suspected delete-and-repost churn, guarded only by a ≥2-day lifetime rule. Days-to-sell
*is* the product; a dealer who spots one wrong number stops trusting all of them. The
unmined `prices` history + `dealer_url` give you a far better repost detector than the
2-day guard.

---

## 3. Positioning

> **Every marketplace shows what sellers are asking. Autolensio is the only source in
> Bulgaria that knows what actually sold, how fast, and after how many price cuts.**

That sentence is defensible, already true in your data, and hard to copy without a year of
`delisted_at` history. Everything monetizable hangs off it:

- **Dealers** — "which of *my* cars are mispriced, and what will that cost me in days"
- **Sellers (consumers)** — "what will I really get, and how fast" → a sourcing lead for dealers
- **Buyers (consumers)** — "am I overpaying, and is this seller getting desperate" → a
  distribution channel for partner dealer inventory
- **Institutions** — residual values & liquidity curves (later; needs the churn fix first)

### 3.1 The unmined price-history play (do this early, it feeds three revenue lines)

`prices` is an array of `{price, date}` snapshots. Reading only `prices->-1` throws away:

| Derived signal | Sells to | Why it matters |
|---|---|---|
| Number of price cuts before sale | Dealer | "Cars in this spec that sold cut price 1.4× on average" — turns a static price into a strategy |
| Depth of total discount (list → sale) | Dealer + consumer | The real negotiation gap, per spec — far better than the current generation-level `askingGapPct` |
| Days since last cut on a *live* listing | Buyer | "This car has sat 62 days and been cut twice" = the buyer's leverage line, and it is genuinely unique content |
| Price trajectory + dealer_url + spec fingerprint | You | A real repost detector, replacing the ≥2-day guard and fixing the 38% problem |

### 3.2 The dealer census (Phase 0 — it is a go-to-market weapon, not a feature)

Counting distinct `dealer_url` with rows-per-dealer tells you **how many dealers you can
already see and how big each one is** — i.e. your actual addressable market and a ranked
outbound list, with each prospect's inventory already scored by your own engine. You can
send a dealer their own scorecard before they have ever heard of you. Measure coverage
first: `dealer_url` only covers marketplace dealers with a storefront whose detail page was
parsed since V30.

---

## 4. The six revenue lines — assessment and verdict

| # | Line | Price point (validate) | Build effort | Data ready? | Verdict |
|---|---|---|---|---|---|
| 1 | **Dealer SaaS** | €49–79 / €149–249 mo | Medium | Yes | **Core. Phase 1–2.** |
| 2 | **Consumer→dealer sell-leads** | €10–25/lead, or bundled | Low-Med | Yes, needs consent | **Phase 3.** Best SaaS upsell |
| 3 | **Promoted partner listings** | Bundled first, CPC later | Medium | Yes | **Phase 3.** The flywheel |
| 4 | **VIN history (affiliate)** | 25–40% rev-share | **Very low** | Yes | **Phase 3. Fastest money in the doc** |
| 5 | **Data & reports** | Free (marketing) → paid API | Low → High | Partly (churn) | **Report now (marketing), API later** |
| 6 | **Transport / empty legs** | €10–30 referral, or 5–8% | Low (referral) / Very high (marketplace) | No | **Referral test only. Don't build a marketplace** |

### 4.1 Dealer SaaS — repackage away from query quotas

The existing FREE/BASIC/PREMIUM/ENTERPRISE tiers meter *models and queries per month*. That
is the wrong axis twice over: dealers don't perceive "a query" as value, and metering
searches punishes the exact engagement you are trying to create. Since the counters are
never written anyway, you can change the axis at zero migration cost.

**Meter inventory size instead** — it scales with dealer size and with the value you deliver:

| Tier | Price | Gate |
|---|---|---|
| **Безплатен** | €0 forever | Market dashboard + search, 3 saved configs. No inventory sync. Acquisition + SEO |
| **Про** | ~€59/mo | Storefront auto-sync up to ~40 live cars, per-car price verdict + aging alerts, margin math, weekly digest, N sell-leads/mo, N VIN checks/mo |
| **Про+ / Мулти** | ~€149–199/mo | Unlimited inventory, competitor tracking (via `dealer_url`), sourcing radar, multi-user, export/API |

Annual −20%. Keep the landing page's "3 месеца безплатно" promise but make it a **real trial
with an end date** — today it is an untracked promise with no `trial_ends_at` anywhere.

### 4.2 Consumer→dealer sell-leads

A `SELL` lead is a car a dealer can buy — sourcing stock is the #1 dealer pain, well above
pricing. You already capture the full spec + email + optional phone, deduplicated by
`(email, intent)`.

**Blocker, non-negotiable:** the form currently promises a free report and nothing else.
Passing that contact to a dealer without an explicit, separately-worded opt-in ("Искам
оферти от проверени автокъщи") is a GDPR problem and a trust problem. Add the checkbox
before a single lead moves.

**Highest-converting moment:** the report email itself. A follow-up 24h later — "Искаш ли
твърда оферта за колата си от проверена автокъща?" — converts a passive report reader into a
consented sell-lead. Reuse `ConsumerReportEmailTemplates` + the tracking/unsubscribe
infrastructure already built in `AdminEmailDispatcher`.

**Package it, don't sell it à la carte** at this volume: "Про includes 5 sell-leads/month in
your region and segment" makes the SaaS tier concrete and avoids a marketplace pricing
argument with 20 dealers.

### 4.3 Promoted partner listings — this is the flywheel, not a side hustle

On `/kupuvam`, the report can end with: *"3 cars matching your spec, listed now by verified
partner dealers"* — each annotated with days-listed and price-vs-market, which no other site
in BG can show. Genuinely useful, not an ad.

The loop this creates is the answer to "why would a dealer import their storefront":

```
consumer buy-report shows partner cars
   → dealers want to appear there
   → dealers import their storefront   ← finally a payoff for the built-but-unused feature
   → you gain verified dealer inventory + dealer_url coverage
   → better per-dealer analytics + better consumer matching
   → more consumer trust → more reports → repeat
```

Make placement a **Pro benefit first**, not a CPC product. At current traffic, CPC yields
noise; inclusion-as-a-benefit yields SaaS conversions.

### 4.4 VIN history — the fastest revenue in this document

`car_offers.vin` already exists and is unused. carVertical / autoDNA / similar EU providers
run affiliate programs with meaningful rev-share (validate current terms and BG coverage).

- **Week 1 version:** an affiliate CTA in the buy report and on each imported dealer car.
  Effort: ~a day. Revenue: immediate, small, and it *measures buyer intent* for you.
- **Later version:** wholesale API + resell at margin, N checks bundled into Pro.

Strategically it matters more than the margin: a VIN check is a *transactional* moment. Your
combined line — *"History: 2 owners, no damage. Market: this spec sells for €12,400 in ~24
days; this listing has sat 47 days and been cut twice"* — does not exist anywhere in Bulgaria.

### 4.5 Data & reports

Split it in two:
- **Public quarterly "Пазарът на употребявани коли в България"** — free, PR/SEO/AI-answer-
  engine fuel. The `BestSellerCampaignService` fastest-mover / long-stayer queries are
  already most of the content, and the landing page's prerender/JSON-LD pipeline is already
  built for exactly this kind of asset. Also fills the deliberately-empty `StatsSection`
  tiles with real numbers.
- **Paid B2B API** (leasing, banks, insurers, remarketing) — residual values + liquidity
  curves. Long sales cycle and it will be diligenced on data quality, so it is gated on the
  churn fix (§3.1). Do not chase before Phase 4.

### 4.6 Transport & empty legs — honest recommendation

BG dealers import heavily from DE/AT/NL/IT, and transport is a real line item they already
track (that is literally what `purchase_price` "incl. мито, ДДС, транспорт" means). So the
demand is real. But an empty-legs marketplace is a **different company**: two-sided, ops-
heavy, cold-start on carrier supply, thin per-transaction margin, and it shares none of your
data moat.

**Do the referral version and let evidence decide.** In the dashboard, when a dealer records
a purchase, offer "Вземи оферти за транспорт" → forward the route + vehicle to 2–3 partner
transporters → per-lead referral fee. ~2 weeks of build, no logistics operations. If dealers
generate real volume, *then* consider carrier-side empty-leg capacity as a separate product
or spin-out. Do not build it on faith.

**Decision, 2026-12:** the carrier side is being built after all, as a board and nothing
more. Carriers get their own app, `apps/carrier` at tovar.autolensio.com: they post trips
(route as ordered stops, date, free spots, optional price per car) and keep the free spots
current. Dealers will search those trips by country pair and reveal a carrier's contact
(`/api/transport/trips`, already in the API); the deal itself happens off-platform. No
booking, payments, tracking or ratings. Not live for dealers yet: the dealer-side search
screen and the loads board ("Товари") come next, and the landing page keeps labelling
transport "Скоро" until dealers can search. Judge it the way this section asks, on evidence:
`transport_contact_reveals` counts every contact a dealer asks for.

**Update, 2026-12-15:** the loads board came before the dealer search. Dealers post a car to
move from the dealer app (`/transport`: city and country at both ends, a pickup window, the
car, an optional price per car) and close it with "Намерих превоз"; carriers see under
Заявки only the loads that fit one of their own upcoming trips with free spots (pickup country
before delivery country on the route, departure from three days before the window to its last
day) and reveal the dealer's contact. Still no booking or payments, and no alerts yet. Dealers
still cannot search trips. The evidence now has two counters: `transport_contact_reveals`
(dealers asking carriers) and `transport_load_contact_reveals` (carriers asking dealers).

**Update, 2026-12-18:** dealers can search trips. The dealer app's Превоз на коли has a
second tab, "Курсове на превозвачи" (`/transport/trips`): every trip still on the board
(active, a free spot, not yet left), soonest first, narrowed by origin country, destination
country and date, each with the carrier, whether the company is checked, the free spots and
the price, and a "Покажи контакта" that writes a `transport_contact_reveals` row. Each load
card says how many trips fit it and opens them, by the same rule that puts the load on those
carriers' Заявки, so both sides agree on what fits. With both sides live, the landing page
drops "Скоро" on transport and replaces its waitlist with sign-up links for each side. Still
no booking, payments, alerts or ratings. Until now no dealer could reach a trip, so
`transport_contact_reveals` counts from this release.

---

## 5. Phased build plan

### Phase 0 — See reality (1–2 weeks, do not skip)

| Task | Status | Where |
|---|---|---|
| **Call `trackQuery()`** on every analytics query so usage is actually recorded | **done** | `ModelAnalyticsQueryService.recordUsage` — tracked after the query succeeds, failure-isolated |
| **Separate metering from enforcement** so turning on measurement doesn't lock pilot dealers out at 5 models/month | **done** | `analytics.usage.enforce-quota` (default `false`); over-quota requests are served and logged |
| **Dealer census** — `dealer_url` coverage %, distinct storefronts, inventory per storefront, registered-or-not | **done** | `GET /api/admin/dealers/market` → `DealerMarketCensusService` |
| **Repost-rate measurement** with a spec+dealer+price fingerprint | **done** | `GET /api/admin/data-quality/repost-rate?windowDays=90` → `DataQualityService` |
| Run the census against prod and record the numbers here | **done** | §1.1 — query verified working in production |
| Run the repost-rate diagnostic and record it | **open** | Endpoint is live; run off-peak |
| **Scraper backfill of `dealer_url` on active offers** — new, and now the gate on all of Phase 1's per-dealer work | **open** | Scraper repo; re-fetch detail pages for the ~43k active offers |
| Instrument login/session events (last_login exists; add per-page or per-endpoint counts) | open | `UserProfileService` / a filter in `infrastructure/` |
| Phone the 20 registered dealers. Ask what they'd pay for. This outranks every code task here | open | — |

Checked and **not** an issue: `carliquidity_dump.sql` and the `*_logs.txt` files were never committed —
they are untracked local files and all four are covered by `.gitignore`. No history rewrite needed.
Keep it that way; the dump does hold real emails and bcrypt hashes.

### Phase 1 — Make it an operations tool ("Моят автопарк, оценен") (3–6 weeks)

The core build. Invert the product so it starts from the dealer's own cars.

1. **Auto-match dealers to their storefront.** Match `users.dealership_name`/`dealership_city`
   against `car_offers.dealer_name`/`dealer_location` to propose a `storefront_url` — so
   import becomes one confirmation click instead of a task. Reuse `StorefrontUrls.normalize`
   (cross-language contract with the scraper's `normalize_storefront_url`).
2. **Per-car verdict.** For every car in `dealer_imported_offers` and `dealer_cars`:
   expected days-to-sell at the current price, price percentile vs. its comparable slice,
   and "cut €X → sell ~Y days sooner" (from the price-history work in §3.1).
   **Reuse, don't rebuild:** `ConsumerValuationService`'s slice ladder (SPEC → PS_RELAXED →
   YEAR_WIDENED → GENERATION) and `ConsumerPriceBandResolver` already solve "find the right
   comparables for one specific car". Extract that ladder into a shared resolver used by both
   the consumer report and the dealer inventory scorer, then feed `ConfigStatsFactory`.
3. **Margin math.** `purchase_price` is captured and never used. Show projected margin at
   market price, margin at current asking, and days of capital tied up.
4. **Aging + repricing alerts.** Weekly email digest: "3 от колите ти минаха 60 дни", "2 са
   с цена над пазара". Reuse the `AdminEmailDispatcher` tracking/unsubscribe plumbing.
   This is the retention loop — the reason to come back without being asked.
5. **Give `/automatic-analytics` its real content** — the dimmed sidebar item and the two
   "Скоро" landing-page badges (real-time demand alerts, monthly listing analysis) are
   promising exactly this. Ship it and the promise stops being a liability.
6. **Outbound scorecard.** Same engine, run over any mobile.bg dealer from the census:
   "Вашите 34 коли в mobile.bg — 9 са над пазарната цена и ще стоят 70+ дни." That is your
   cold-open and it converts because it is about them, not about you.

Key files: `application/service/` (new dealer-analytics service, alongside the existing
dealer services), `SoldCarAnalyticsCalculator`, `ConfigStatsFactory`,
`CarOfferAnalyticsRepository` (new price-history queries), `login-anchor` `Garage.tsx`.

### Phase 2 — Turn on money (4–6 weeks, overlaps Phase 1)

1. **Payment provider.** Recommend **Paddle** over Stripe *if* EU VAT/MOSS handling is a
   burden you don't want (merchant-of-record); Stripe if you have the BG entity and
   accounting handled. Decide before writing checkout code.
2. **Plan assignment path** — today nothing writes `user_subscription_plans`, so everyone
   is FREE by fallback. Needs: webhook → plan upsert, `trial_ends_at`, upgrade/downgrade,
   and an admin override.
3. **Repackage tiers by inventory size** (§4.1) — the quota columns can be reinterpreted;
   no migration pain because the counters were never populated.
4. **Wire the upgrade funnel that's already half-built.** `DashboardFooter`'s `UsageMeter`
   bars turn yellow at 80% and red at 100% with **no upgrade button attached** — the clearest
   unfinished hook in the product.
5. **Finish the legal docs.** `login-anchor/src/content/legal/{terms,privacy}.ts` are full of
   `{{TODO}}` (company, ЕИК, address, payment provider, refunds, retention, liability) and
   render a draft banner. `TERMS_VERSION` is already being stored at registration, and the
   landing page has a *second, unsynchronized* set of legal pages. Blocking for paid launch.

### Phase 3 — Consumer flywheel + fast money (parallel, 3–5 weeks)

1. Sell-lead consent checkbox on `ConsumerLead.tsx` + a `contact_consent` column on
   `consumer_leads`; 24h follow-up email offering a firm dealer offer.
2. Sell-lead routing to dealers (region + segment matched), bundled into Pro.
3. Partner listings in the `/kupuvam` report — matched from `dealer_imported_offers`.
4. **VIN affiliate CTA** in the buy report and per imported car (~1 day, ship it in Phase 0
   if you want revenue on the board early).

### Phase 4 — Expansion, gated on evidence

- Public quarterly market report → then the paid B2B API (needs the churn fix).
- Transport referral test (§4.6). Empty legs only if the test produces volume.
- Second marketplace (the scraper is already factory-patterned) or Serbia/Croatia — the
  landing page already ships `sr`/`hr` locales and `areaServed: [BG, RS, HR, BA]`, but the
  dashboard hardcodes country=България. Do not open a second country before one is paying.

---

## 6. Rough revenue model (to sanity-check, not to believe)

Assuming a €59 Pro / €169 Pro+ mix and no lead or VIN revenue:

| Paying dealers | Mix | MRR |
|---|---|---|
| 10 | 8× Pro, 2× Pro+ | ~€810 |
| 30 | 24× Pro, 6× Pro+ | ~€2,430 |
| 75 | 60× Pro, 15× Pro+ | ~€6,075 |

The census in Phase 0 tells you the real denominator. Sell-leads, VIN rev-share and
placement stack on top and are what push per-dealer ARPU above the subscription line.

---

## 7. Risks

| Risk | Mitigation |
|---|---|
| **38% repost churn undermines the headline metric** | Price-history + `dealer_url` fingerprint detector (§3.1) before any institutional sale |
| **Thin `dealer_url` coverage** breaks auto-match and competitor features | Measure in Phase 0 *before* committing to Phase 1 item 1; fall back to manual storefront paste |
| mobile.bg blocks or changes structure — single point of failure | Scraper is factory-patterned; a second source is insurance, not growth |
| Passing consumer leads without explicit consent | Consent checkbox is a hard gate on Phase 3 |
| Legal docs are unsigned `{{TODO}}` drafts | Phase 2 blocker for any paid launch |
| Turning on quota enforcement before there is anything to upgrade to | Metering and enforcement are now separate switches; enforcement ships with billing |
| Building 6 revenue lines at once and shipping none | The phase gates exist for this reason |

---

## 8. Verification

Phase 0 — **still outstanding, needs a running Postgres.** The unit tests pass (272 tests; the
one failure is the Spring context test, which cannot start without a database) but the three new
native queries have never executed against a real server. Native SQL + interface projections fail
at runtime, not at compile time, so until this is done the census and repost numbers are unproven:

1. Start the DB (`docker-compose up -d`) or point at a scratch copy of prod.
2. Boot the app and run an analytics query as a test user; confirm rows now appear in
   `user_analytics_usage` and `user_usage_limits` (both are currently empty in prod).
3. `GET /api/admin/dealers/market` — record `dealerCoveragePct`, `distinctDealers`,
   `registeredDealers` in §1 above. **`dealerCoveragePct` is the go/no-go for Phase 1 item 1.**
4. `GET /api/admin/data-quality/repost-rate?windowDays=90` — record the spec/dealer pair against
   the ~38% figure currently quoted from memory. Run it off-peak; it is a heavy self-join.

Phase 1: the `/verify` skill covers running the API locally without touching the real dev DB
or sending live Zoho mail; `/run` and the login-anchor recipe (dev server on :8080, mocked
`/api` + seeded localStorage auth) cover the dashboard. End-to-end: import a real storefront
against a scratch DB, confirm each car gets a verdict, and confirm the weekly digest renders.

Phase 2: exercise a full checkout in the provider's sandbox → webhook → `user_subscription_plans`
row → plan badge and quota change in `/profile` and `DashboardFooter`.

Tests: `JAVA_HOME=D:\Programs\Java\jdk` + `JWT_SECRET` required; `*IT` Testcontainers classes
need an explicit `-Dtest` or `mvnw test` silently skips them. Migrations are only proven by a
real boot against a scratch DB, never by `mvnw test`.

---

## 9. The one-line version

Stop selling market research to dealers who don't research, and start selling them a verdict
on their own inventory — then use the consumer reports you already generate to feed those
dealers stock and buyers, and take a cut of the VIN checks and transport they were going to
buy anyway.
