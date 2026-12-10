---
paths:
  - "services/api/**/*Scraper*"
  - "services/api/**/*ScrapeRun*"
  - "services/api/**/SystemState*"
---

# Scraper integration

`ScraperHttpAdapter` is the only thing that talks to the scraper service (`app.scraper.base-url`, default `http://localhost:8080`). It implements two ports: `ScraperMetricsPort` (`GET /metrics` — nightly-scheduler health) and `ScraperRunPort` (`POST /run` to trigger a scrape, `GET /run` to poll it). Timeouts are deliberately short (3s connect / 5s read): every call is either a cheap read or the scraper's synchronous "resolve the selection and take the lock" step, so nothing here ever waits on the ~2h scrape itself.

**Runs are globally exclusive, and the lock is shared with the nightly scheduled run (21:25, ~1.5-2h).** Two consequences the API is built around:

- A `POST /run` while anything is running gets a 409 → `ScraperBusyException` → our 409 `SCRAPER_BUSY`, with `details.currentRun` showing what holds the lock. This means **retry later**; nothing auto-retries, since hammering a two-hour run is pointless load.
- Conversely, a manual run still going at 21:25 **skips that night's scheduled run**. So `ScraperRunService` estimates the finish time (`app.scraper.minutes-per-endpoint` × endpoint count) against the scraper's own `next_run_scheduled` and returns a `MAY_SKIP_NIGHTLY` warning on the 202 when the run would overrun it. It warns rather than blocks — the admin may have meant it. The due time is read from the scraper rather than hardcoded to 21:25, so rescheduling on that side does not silently make this wrong.

`ScraperRunStatus.UNAVAILABLE` (scraper unreachable) is deliberately distinct from `IDLE` — conflating them would make a UI offer a "Start run" button that can only fail. Scraper-side 401/503 (bad token, manual runs not wired up) are *our* misconfiguration, not the caller's, so they surface as 502 `SCRAPER_UNAVAILABLE`, never as a 4xx blamed on the admin.

`SystemStateDto` carries `manualRun` alongside `scraper`, so the existing 5s `/topic/system-state` websocket push (`SystemStatePublisher`) live-updates a run with no client polling — one extra scraper call per tick app-wide, not per client.

## Configuration

Scraper knobs under `app.scraper`: `base-url` (env `SCRAPER_BASE_URL`), `token` (env `SCRAPER_TOKEN` — empty means no `Authorization` header is sent; the scraper only enforces one when configured on its side), and `minutes-per-endpoint` (env `SCRAPER_MINUTES_PER_ENDPOINT`, default `0.9`), the per-endpoint runtime estimate behind the `MAY_SKIP_NIGHTLY` warning. `0.9` is the pessimistic end of the observed 90-120 min for ~139 endpoints — better to over-warn about skipping a nightly than under-warn.
