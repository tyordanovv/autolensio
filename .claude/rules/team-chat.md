---
paths:
  - "services/api/**/*TeamDigest*"
  - "services/api/**/*TeamChat*"
  - "services/api/**/*TeamStats*"
  - "services/api/**/*TeamAlert*"
  - "services/api/**/telegram/**"
  - "services/api/**/OutboundHttpClients*"
  - "services/api/**/OutboundCallLogger*"
  - "services/api/**/ScheduledJobLoggingAspect*"
  - "services/api/**/RequestLoggingFilter*"
  - "services/api/**/WebAppVersion*"
  - "services/api/**/DeployedVersion*"
---

# Team chat (Telegram)

The team's private Telegram group (@autolensio_bot is a member) gets these messages, from two places:

- **Deploy notices** come from GitHub Actions, not the API: every deploy workflow ends with `.github/actions/telegram-deploy-notice` (`if: always()`, `continue-on-error`), so the group hears about failed deploys too and a Telegram outage never fails one. Repo secrets `TELEGRAM_BOT_TOKEN` and `TELEGRAM_CHAT_ID`; without them the step does nothing. A new app's deploy workflow ends with the same step.
- **The morning digest** comes from the API: `TeamDigestJob` (09:00 Sofia, `app.team-digest.cron`) → `TeamDigestService` → `TeamChatPort` → `TelegramBotAdapter`. Same two values, as server env vars `TELEGRAM_BOT_TOKEN` / `TELEGRAM_CHAT_ID`; without them every job here runs and posts nothing, which is what keeps a local copy of production quiet.
- **Weekly stats** (`TeamStatsJob`, Mondays 09:05, `app.team-stats.cron` → `TeamStatsService`): last Monday to Sunday against the week before, from one native query (`TeamStatsPersistenceAdapter`, pinned by `TeamStatsPersistenceIT`). `/stats` gives the last seven days up to now. Admin accounts are left out of every user-side count. "Влизали" reads `users.last_seen_at`, which only keeps the latest visit, so it counts everyone seen since the period began (up to now) and has no figure for the period before.
- **Failure alerts** (`TeamAlertService`): a cron job that throws, posted by `ScheduledJobLoggingAspect` as it fails (at most once per job per `app.team-alerts.job-failure-cooldown`, 6 h); 5xx responses, counted by `RequestLoggingFilter` under their logged path and posted as one message every 5 minutes, at most once per `server-error-cooldown` (30 min), with a trace id per line; and the scraper, checked each morning at 07:30 (`scraper-check-cron`): unreachable, last run failed, or no finished run for `scraper-stale-after` (30 h). The state is in memory, so a restart forgets what was posted; the scraper is checked daily rather than watched so that a deploy can't make it repeat or miss an alert. Fixed-delay jobs are not reported by the aspect, so a failing alert never alerts.
- **Command replies and buttons**: `TeamChatPollJob` polls `getUpdates` every 5 s (`app.telegram.poll-interval-ms`; short polling, so the shared scheduler thread is never held) → `TeamChatCommandService`. `/version` reports the commit each app runs, `/stats` the last seven days, `/help` and `/start` list the commands. Only updates from the configured chat count, and commands sent before the process started are skipped (button presses are not: someone pressed during a deploy and meant it). **Only one process may poll a bot**: a second API with the production token (a laptop) would take the updates away from the server.

**"✅ Потърсен" buttons.** The digest carries one button per account still to contact (up to `TeamDigestService.MAX_BUTTONS`, 40), its data `contacted:<userId>`, which must stay within Telegram's 64 bytes (a longer id gets no button). A press goes to `TeamChatContactService`: it writes a CRM note dated today in Sofia (never after the server's today, which `CrmNote` refuses) saying "Потърсен. Отбелязано в Telegram от <name>", and the button becomes "✔ <name> · <presser>" with data `done:<userId>`. `user_crm_notes.author_user_id` must be an account and a Telegram user is not one, so the note is written in the name of the first `security.admin-emails` address that has an account; with none, nothing is recorded and the presser is told to use the admin panel. Someone already contacted is not recorded twice. Several presses under one message in one poll are applied on top of each other, or the second edit would bring back the first button.

**Where versions come from.** The API's from its own `BuildProperties`: the deploy passes `-Dcommit.sha` / `-Dcommit.subject` and the `build-info` goal in `pom.xml` writes them (`local` otherwise). The dealer and carrier apps' from `<app url>/version.json`, which their deploys write into `dist/` (`WebAppVersionHttpAdapter`; nginx answers a missing file with `index.html`, read as "not stamped yet"). The app URLs are `app.frontend-url` and `app.carrier-frontend-url`.

**Digest semantics.** "Registered yesterday" is the previous Sofia calendar day; "to contact" is every account created in the last `app.team-digest.contact-window-days` (14) finished days with no contact date in its CRM notes (`crm.md`). A contact date, from the button or the admin panel, is the only thing that takes someone off the list; a note without a date does not, and the digest says so next to the name. Admin accounts (`security.admin-emails`) are left out of both. Nothing is posted on a day with no registrations and nobody to contact. Accounts registered today wait for tomorrow's digest, so every number covers whole days.

**The bot token is in the URL path** (`/bot<token>/sendMessage`). That is why `OutboundHttpClients.builder(service, pathMask)` exists: the adapter masks the path in the outbound call log, and it rethrows every `RestClientException` as a message with the token cut out and **no cause**, because the cause's message quotes the full URL and the job-failure log prints the stack trace. Keep both if the adapter changes.

**Formatting.** Telegram HTML mode: only `&`, `<`, `>` are escaped, and every user-typed value goes through `TeamDigestService.escape`, which also turns line breaks into spaces; so does every error text an alert quotes. Messages over 4096 characters are split between paragraphs (or lines), never inside one, so no tag may span a line break. Buttons go under the last part.
