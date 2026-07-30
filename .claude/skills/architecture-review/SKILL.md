---
name: architecture-review
description: Periodic hexagonal/DDD architecture audit for autolendio-analytics — runs the ArchUnit suite, then checks the things import-graph rules structurally cannot see (data ownership, cross-module transactions, anemic models, extraction-readiness of the analytics module). Use when asked to "check the architecture", "review DDD/hexagonal compliance", or before/after a change that touches module boundaries.
---

# Architecture review: autolendio-analytics

Two layers of defense exist here, and this skill is the second one:

1. **Mechanical (fast, always right when it fires):** `src/test/java/com/autolendio/autolendio_analytics/architecture/HexagonalArchitectureTest.java` (ArchUnit). It catches import-graph violations — domain reaching into adapter/infrastructure, output adapters reaching into the web layer, and any module outside `application.service.analytics` depending on it directly.
2. **Semantic (this skill, judgment-based):** everything ArchUnit cannot see because it isn't expressed as a Java import — shared database tables, cross-module transactions, anemic domain models, naming drift, and whether the analytics module is *actually* extractable today, not just import-clean.

Always run step 1 before step 2 — no point doing judgment-based review on top of a build that's already red.

## Step 1 — run the mechanical check

```bash
JAVA_HOME=D:/Programs/Java/jdk JWT_SECRET=<32+ chars> ./mvnw test -Dtest=HexagonalArchitectureTest
```

Report pass/fail per rule. If something fails, that's the finding — don't proceed to guess at semantic issues the build already tells you about.

## Step 2 — semantic checklist

Work through each dimension against the **current** code (`git diff` against a baseline is useful if the user names one, e.g. "since last review" or a specific commit — otherwise review the working tree as-is). For each dimension, only report something if it's a genuine finding, not a restatement of the checklist.

### a. Data ownership / shared tables
The clean-import boundary between modules can still hide a shared-table dependency underneath. Check whether any `application.service.<module>` outside analytics writes to or reads from tables that `adapter/out/persistence/adapter/caroffer/**` and `CarOfferAnalyticsRepository` treat as analytics-owned (`car_offers` and friends). A known existing case, intentional per CLAUDE.md: `DealerOfferImportService.stampDealerUrl` (dealer/import module) writes into `car_offers` through `CarOfferCommandPort` — this is import-clean (goes through a domain port) but is real *data* coupling: extracting analytics as its own service means this write either moves with it or needs to become a cross-service call. Flag any *new* instance of this pattern (a non-analytics module reading/writing a `car_offers`-backed port) the same way; don't re-flag the known one unless its shape changed.

### b. Cross-module transactions
Grep for `@Transactional` methods that call into both an analytics-owned port and another module's port in the same method. A single local transaction spanning two modules' data is invisible to ArchUnit (it's still just method calls) but is a hard blocker for extraction — it becomes a distributed transaction the moment analytics is a separate service.

### c. Anemic vs. rich domain models
Spot-check `domain/model/*.java`: business rules (validation, state transitions, invariants) belong on the domain object, not scattered across the calling application service. This codebase already accepts DTO-typed ports as a deliberate convention (see CLAUDE.md / [[project structure]]) — don't flag that. Do flag a domain class that's pure getters/builder with all its actual behavior living in a service, when that behavior is a genuine invariant of the entity (not just orchestration).

### d. Ubiquitous language drift
Compare naming across layers for the same concept (entity field name vs. domain field vs. DTO/response field vs. what CLAUDE.md calls it). Renames that happened in one layer and not the others are a common source of confusion and worth flagging even though they compile fine.

### e. Extraction-readiness verdict for `application.service.analytics`
Beyond "nothing imports it directly" (already enforced), assess:
- Does it need its own datastore, or can it start as a read replica / shared Postgres instance? (Informational — CLAUDE.md's `car_offers` caveats are the relevant context.)
- Any Spring-level coupling beyond DI (shared `ConcurrentMapCacheManager` caches, shared `@Scheduled` jobs like `DataStandardizationJob` clearing caches it doesn't own, shared websocket/system-state publishing)?
- Any config (`application.yml` keys under `analytics.*`) that's actually read by non-analytics code, or vice versa?

Give a one-paragraph current verdict: what would have to move together on day one of extraction, and what's already clean.

## Reporting

Use the `ReportFindings` tool for the output — one entry per genuine finding (file, summary, concrete failure/consequence scenario), ranked most-important first. If nothing survived the review, report an empty list rather than padding it with restated checklist items. Do not auto-fix anything found here — this is a review; propose the fix in the finding and apply it only if asked, same as the ArchUnit violations were handled (found → confirmed with the user → fixed).
