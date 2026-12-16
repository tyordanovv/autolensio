---
paths:
  - "services/api/**/*TeamDigest*"
  - "services/api/**/*TeamChat*"
  - "services/api/**/telegram/**"
  - "services/api/**/OutboundHttpClients*"
  - "services/api/**/OutboundCallLogger*"
  - "services/api/**/WebAppVersion*"
  - "services/api/**/DeployedVersion*"
---

# Team chat (Telegram)

The team's private Telegram group (@autolensio_bot is a member) gets three kinds of messages, from two places:

- **Deploy notices** come from GitHub Actions, not the API: every deploy workflow ends with `.github/actions/telegram-deploy-notice` (`if: always()`, `continue-on-error`), so the channel hears about failed deploys too and a Telegram outage never fails one. Repo secrets `TELEGRAM_BOT_TOKEN` and `TELEGRAM_CHAT_ID`; without them the step does nothing. A new app's deploy workflow ends with the same step.
- **The morning digest** comes from the API: `TeamDigestJob` (09:00 Sofia, `app.team-digest.cron`) → `TeamDigestService` → `TeamChatPort` → `TelegramBotAdapter`. Same two values, as server env vars `TELEGRAM_BOT_TOKEN` / `TELEGRAM_CHAT_ID`; without them the job runs and posts nothing, which is what keeps a local copy of production quiet.
- **Command replies** come from the API too: `TeamChatPollJob` polls `getUpdates` every 5 s (`app.telegram.poll-interval-ms`; short polling, so the shared scheduler thread is never held) → `TeamChatCommandService`. `/version` reports the commit each app runs; `/help` and `/start` list the commands. Only commands from the configured chat count, and ones sent before the process started are skipped. **Only one process may poll a bot**: a second API with the production token (a laptop) would take the commands away from the server.

**Where versions come from.** The API's from its own `BuildProperties`: the deploy passes `-Dcommit.sha` / `-Dcommit.subject` and the `build-info` goal in `pom.xml` writes them (`local` otherwise). The dealer and carrier apps' from `<app url>/version.json`, which their deploys write into `dist/` (`WebAppVersionHttpAdapter`; nginx answers a missing file with `index.html`, read as "not stamped yet"). The app URLs are `app.frontend-url` and `app.carrier-frontend-url`.

**Digest semantics.** "Registered yesterday" is the previous Sofia calendar day; "to contact" is every account created in the last `app.team-digest.contact-window-days` (14) finished days with no contact date in its CRM notes (`crm.md`). Logging a call with a date in the admin panel is the only thing that takes someone off the list; a note without a date does not, and the digest says so next to the name. Admin accounts (`security.admin-emails`) are left out of both. Nothing is posted on a day with no registrations and nobody to contact. Accounts registered today wait for tomorrow's digest, so every number covers whole days.

**The bot token is in the URL path** (`/bot<token>/sendMessage`). That is why `OutboundHttpClients.builder(service, pathMask)` exists: the adapter masks the path in the outbound call log, and it rethrows every `RestClientException` as a message with the token cut out and **no cause**, because the cause's message quotes the full URL and the job-failure log prints the stack trace. Keep both if the adapter changes.

**Formatting.** Telegram HTML mode: only `&`, `<`, `>` are escaped, and every user-typed value goes through `TeamDigestService.escape`, which also turns line breaks into spaces. Messages over 4096 characters are split between paragraphs (or lines), never inside one, so no tag may span a line break.
