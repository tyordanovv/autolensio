# CLAUDE.md

Autolensio monorepo: software for used-car dealerships in the Balkans (market analytics, live) and a car-transport load board (carriers post trips in their own app and see the loads dealers post from the dealer app, those that fit their trips first; dealers search carriers' trips in the dealer app, and each of their loads shows the trips that fit it). Each app and service has its own `CLAUDE.md` with commands and architecture; read it before working there.

| Folder | What | Stack | Deploys via |
|---|---|---|---|
| `services/api/` | REST API for every app (auth, analytics, garage, transport, admin, emails) | Spring Boot 4, Java 25, PostgreSQL, Flyway | `.github/workflows/deploy-api.yml` → JAR in `/opt/autolensio-analytics`, systemd `javaapp` |
| `apps/dealer/` | Dealer dashboard (was the `login-anchor` repo): market analytics, the garage, and Превоз на коли (the dealer's loads, carriers' trips) | React 18, Vite, TanStack Query, i18next | `.github/workflows/deploy-dealer.yml` → `/opt/frontend` |
| `apps/carrier/` | Carriers' app at tovar.autolensio.com: post trips, keep free spots current, see dealers' loads, those on their routes first | React 18, Vite, TanStack Query, Tailwind, Motion | `.github/workflows/deploy-carrier.yml` → `/opt/tovar` (nginx vhost in `apps/carrier/deploy/`) |
| `docs/` | Product-wide docs (`STRATEGY.md`) | | |

Still in their own repos, to be moved in later: `autolensio-scraper` (Python, → `services/scraper`), `autolensio-admin-fe` (→ `apps/admin`), `market-insights-hub` / `autolensio-landing-page-fe` (landing, → `apps/landing`).

## Conventions

- Run commands from the app's or service's folder, not the repo root. There is no root `package.json` yet; JS workspaces (pnpm) come with the first shared package.
- Every app and service deploys to the same server with the same `DEPLOY_*` secrets. Each workflow has a `paths:` filter so a change only redeploys what it touched; a workflow can also be started by hand (`workflow_dispatch`).
- Every deploy workflow ends by posting its outcome to the team's Telegram channel through `.github/actions/telegram-deploy-notice` (secrets `TELEGRAM_BOT_TOKEN`, `TELEGRAM_CHAT_ID`); a new app's workflow does the same. The API posts a morning digest to the same channel (`.claude/rules/team-chat.md`).
- Contracts between apps (terms version, Google client id, email deep links, transport countries, storefront URL normalisation with the scraper) are listed in `services/api/CLAUDE.md`. Inside this repo, change both sides in the same commit. The terms version lives in three places (API, dealer app, carrier app); `apps/carrier/src/test/contracts.test.ts` fails when they differ.
- Dealer and carrier accounts share one login API but not one app: each app refuses the other's accounts at sign-in and links to the right one (`.claude/rules/transport.md`).
- Schema changes: deploy the API (Flyway) before anything that depends on the new columns.
- nginx on the server is configured by hand (root), never by a workflow. `deploy/nginx/security-headers.conf` holds the security headers every site includes; its header says where. Cloudflare sits in front of nginx, which is why the API reads the client's address through `ClientIp` (`services/api/CLAUDE.md` → Security).
- `.claude/rules/*.md` are the API's subsystem rules, path-scoped to `services/api/**`.
