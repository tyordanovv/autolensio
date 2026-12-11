# CLAUDE.md

Autolensio monorepo: software for used-car dealerships in the Balkans (market analytics, live) and a car-transport load board (dealers and carriers; backend partly built, no UI yet). Each app and service has its own `CLAUDE.md` with commands and architecture; read it before working there.

| Folder | What | Stack | Deploys via |
|---|---|---|---|
| `services/api/` | REST API for every app (auth, analytics, garage, transport, admin, emails) | Spring Boot 4, Java 25, PostgreSQL, Flyway | `.github/workflows/deploy-api.yml` → JAR in `/opt/autolensio-analytics`, systemd `javaapp` |
| `apps/dealer/` | Dealer dashboard (was the `login-anchor` repo) | React 18, Vite, TanStack Query, i18next | `.github/workflows/deploy-dealer.yml` → `/opt/frontend` |
| `apps/carrier/` | Carrier dashboard demo (sample data, no API calls) | React 18, Vite, Tailwind, motion, three | `.github/workflows/deploy-carrier-demo.yml` → GitHub Pages, voz-demo.autolensio.com |
| `docs/` | Product-wide docs (`STRATEGY.md`) | | |

Still in their own repos, to be moved in later: `autolensio-scraper` (Python, → `services/scraper`), `autolensio-admin-fe` (→ `apps/admin`), `market-insights-hub` / `autolensio-landing-page-fe` (landing, → `apps/landing`). The real carrier dashboard will grow out of the demo in `apps/carrier`.

## Conventions

- Run commands from the app's or service's folder, not the repo root. There is no root `package.json` yet; JS workspaces (pnpm) come with the first shared package.
- Every app and service deploys to the same server with the same `DEPLOY_*` secrets. Each workflow has a `paths:` filter so a change only redeploys what it touched; a workflow can also be started by hand (`workflow_dispatch`).
- Contracts between apps (terms version, Google client id, email deep links, storefront URL normalisation with the scraper) are listed in `services/api/CLAUDE.md`. Inside this repo, change both sides in the same commit.
- Schema changes: deploy the API (Flyway) before anything that depends on the new columns.
- `.claude/rules/*.md` are the API's subsystem rules, path-scoped to `services/api/**`.
