# CLAUDE.md

This file provides guidance to Claude Code when working in the carrier app, `apps/carrier` in the Autolensio monorepo: the web app at tovar.autolensio.com where car-transport companies (превозвачи) post their trips and keep the free spots current. Commands below run from this folder. It talks to the shared API in `services/api`. How it looks and moves is in [DESIGN.md](DESIGN.md); read it before any UI change, and if the code and DESIGN.md disagree, DESIGN.md wins.

## Commands

```bash
npm run dev          # Vite on http://localhost:8082, API from .env.development (localhost:8081)
npm run build        # tsc --noEmit, then vite build into dist/
npm run lint         # ESLint
npm test             # vitest once (jsdom)
npm run test:watch
npx vitest run src/test/tripDraft.test.ts   # one file
```

Deploy: `.github/workflows/deploy-carrier.yml` (a push to main that touches `apps/carrier/**`, or started by hand) runs the tests, builds, and copies `dist/` to `/opt/tovar` on the shared server. The nginx vhost and the one-time server setup are in [deploy/nginx.conf](deploy/nginx.conf).

## What it does, and what it doesn't

- Carriers register (company name, city, phone, optional ЕИК), verify their email and sign in. Email and password only: no Google sign-in here.
- **Моите курсове** (`/trips`), laid out like the carrier demo at voz-demo.autolensio.com: upcoming trips as cards, earliest first, each with a date block, the route line, the price and the transporter (drawn with the trip's own `capacity`) with a free-spots stepper; a Предстоящи / Приключили switch for finished trips. A trip at 0 spots shows "Пълен". The footer has the cars waiting along the route (`carsWaitingByTrip`), the "активен" switch (pausing takes the trip off dealer search and out of load matching, `PATCH /carrier/trips/:id/active`), "Заявки по курса →" and "Изтрий". The demo's KPI tiles are left out: no data behind them.
- **Trip editor**: a panel over the list ("Публикувай свободни места"). `/trips/new`; `/trips/:id` to edit; `/trips/new?from=:id` copies a trip to the next week; `/trips/new?from=:id&reverse=1` is its way back (stops reversed, no date). `/trips/new?load=:id` plans a trip for a load that fits none ("Публикувай курс за тази заявка"). A trip has 2 to 8 stops (country + city), a departure date, free spots, the transporter's capacity (1 to 20, default 8, a new trip takes the latest trip's) and an optional price per car. Past trips open read-only (copy, way back, delete).
- **Заявки** (`/loads`), laid out like the demo's requests screen: every open load dealers posted from the dealer app (`GET /carrier/loads?scope=all`; a load is one or more car lines, a model with its year, how many and whether they are drivable, `loadModels` / `loadTitle` / `notDrivableCount` in [src/lib/loads.ts](src/lib/loads.ts); cars that don't run are tagged "Не е в движение" on the row and in the panel), each with the carrier's trips it fits (`matchingTripIds`; the API does the matching, `TransportLoad.fitsTrip`, `.claude/rules/transport.md`). Tabs "По курсовете ми" (the default: loads that fit a trip) and "Всички"; search, order and filters (trip, from and to country, priced only) live in the address, pure functions in [src/lib/loadFilters.ts](src/lib/loadFilters.ts); `?trip=:id` comes from a trip card. Beside the list on `lg`: the map (`LoadsMap`, [src/lib/geo.ts](src/lib/geo.ts): the demo's dot grid and projection plus a gazetteer of city names) and the busiest directions. A row opens the load panel (`?load=:id`, `LoadSheet`): the map, the facts, the fitting trips or "Публикувай курс за тази заявка", and "Покажи контакта", which reveals name, phone and email (a POST the dealer sees as a count). Private sellers, offers through the app and "проверена" dealers from the demo are left out: no data behind them, and the deal is by phone.
- **Профил** (`/profile`): company details, account, password, campaign emails, language, sign out.
- **Not built: dealers searching trips.** The API can already search trips for dealers (`GET /api/transport/trips`), but the dealer app has no screen for it yet, so nothing here may say or imply that dealers see posted trips; dealers only post loads, and every carrier sees every open load. Nor are there alerts: a carrier sees new loads by opening Заявки. Same honest-data rule as the landing site: what isn't live is labelled "Скоро" or left out.

## Architecture

**Stack:** React 18, Vite 8, TypeScript (strict), Tailwind 3, TanStack Query 5, React Router 6, Motion 12 (`LazyMotion` + `domAnimation`, `strict`: use `m.*`), sonner. No component library, no icon set.

- **Routing** ([src/App.tsx](src/App.tsx), `AppRoutes`): `AuthLayout` (ink brand band beside the form) holds `/login` and `/register` (both `GuestOnly`), `/verify-email`, `/forgot-password`, `/reset-password`. `RequireCarrier` ([src/components/guards.tsx](src/components/guards.tsx)) holds `/trips`, `/loads` and `/profile` inside `AppShell` (ink sidebar on `lg`, ink top bar below); it sends a dealer account to a "wrong app" screen. `/trips/new` and `/trips/:id` are child routes of `/trips`: `Trips` renders them through its `<Outlet />` as a `Sheet` (native modal `<dialog>`, [src/components/Sheet.tsx](src/components/Sheet.tsx)), and closing the panel navigates back to `/trips`. `/` redirects to `/trips`. The sidebar's trip count, load count and next trip read `useTrips()` / `useLoads()` and are mounted only once `useMe()` says CARRIER: a dealer session must never call `/carrier/**`.
- **API client** ([src/lib/api.ts](src/lib/api.ts)): `api<T>(path, options)` adds the Bearer token and turns the API's `{error, message, details.errors}` into `ApiError(status, code, fieldErrors)`; a network failure is `ApiError(0, "NETWORK")`. A 401 or 403 on an authenticated call ends the session once (toast, back to `/login`, remembered destination) unless the caller passes `allowAuthError` and the code is a business error rather than `JWT_*` (wrong current password). `errorMessage(error, t)` turns codes into copy.
- **Session renewal** (api.ts): the access token lasts 24 hours and carriers sign in once. `api()` renews it through `POST /auth/refresh` when it runs out within a minute (judged from `expires_in` on this device's clock, so a wrong clock doesn't matter), and again, then resends, when the API answers 401 `JWT_*` anyway. One renewal at a time: this tab's requests share it, other tabs wait on the `tovar-session-renewal` Web Lock and then use the session it stored. Never send one refresh token twice: after the API's 60-second grace that ends the session. A refused refresh (400/401) ends the session once; a network failure or a 5xx keeps it. [src/test/session.test.ts](src/test/session.test.ts) pins all of this.
- **Auth** ([src/lib/auth.tsx](src/lib/auth.tsx)): the session (`accessToken`, `expiresAt`, `refreshToken`, `userId`) is in `localStorage` under `tovar_session` (in memory when storage is blocked) and follows sign-in and sign-out in other tabs. `useAuth()` exposes `userId`, never the token, and the query cache is cleared only when the account changes, so a renewal keeps it. Sign-out also posts the refresh token to `/auth/logout`, without waiting for it. A login or verify response whose `account_type` isn't `CARRIER` is refused before anything is stored (`DealerAccountError`, with a link to the dealer app); the dealer app does the mirror image with `CARRIER_ACCOUNT`. Registration sends `accountType: "CARRIER"` and `TERMS_VERSION`.
- **Data hooks**: `useTrips`, `useSaveTrip`, `useDeleteTrip`, `useSetTripActive` (optimistic, reverts on failure) in [src/lib/trips.ts](src/lib/trips.ts); `useLoads`, `useRevealLoadContact`, `useLoadContact` (a revealed contact kept in the query cache, never fetched on its own) in [src/lib/loads.ts](src/lib/loads.ts), refreshed by every trip save, delete and confirmed free-spots change, since which loads fit follows the trips (and the pause); `useMe`, `useUpdateCompany`, `useChangePassword`, `useMarketingConsent` in [src/lib/profile.ts](src/lib/profile.ts). Saves write the cache, then invalidate.
- **Free spots** (`setFreeSpots` in trips.ts): optimistic, debounced 450 ms per trip, at most one request in flight per trip, newest value wins; a failure goes back to the last value the server confirmed and toasts. Three quick taps send one PATCH. [src/test/freeSpots.test.ts](src/test/freeSpots.test.ts) pins this, including the out-of-order race.
- **Form logic outside React**: [src/lib/tripDraft.ts](src/lib/tripDraft.ts) (draft from a trip for edit, copy or way back; validation; the API body), [src/lib/dates.ts](src/lib/dates.ts) (ISO date strings and UTC arithmetic, so no timezone shifts; short day and month names spelled out, because ICU builds disagree on Bulgarian short months), [src/lib/price.ts](src/lib/price.ts) ("1 200,50 €" parses).
- **i18n** ([src/lib/messages.ts](src/lib/messages.ts), [src/lib/i18n.tsx](src/lib/i18n.tsx)): `bg` (the default) is the source of truth and `en: Messages` must have its shape, which the compiler and `messages.test.ts` enforce. The choice is stored under `tovar-language`. Copy says "ти" (like the demo; the API's emails still say "Вие"), is sentence case and uses no em dashes.
- **Countries** ([src/lib/countries.ts](src/lib/countries.ts)): the 37 codes the API accepts, names from `Intl.DisplayNames`, the seven most frequent listed first, a few city suggestions for each of those.

## Contracts (change both sides in the same commit)

- `TERMS_VERSION` ([src/lib/legal.ts](src/lib/legal.ts)) = the API's `app.legal-terms-version` = the dealer app's `TERMS_VERSION`. The Terms and Privacy pages are the dealer app's (`/terms`, `/privacy`), linked from here.
- `SUPPORTED_COUNTRIES` = the API's `SupportedCountries`.
- `POST /auth/refresh` and `POST /auth/logout` take `{refreshToken}`; login, verify and refresh answer with `refresh_token` and `expires_in` in seconds (`AuthResponse` in api.ts).
- The API builds a carrier's verify and reset links from `app.carrier-frontend-url` (env `APP_CARRIER_FRONTEND_URL`, default `https://tovar.autolensio.com`) plus `/verify-email?token=` and `/reset-password?token=`: keep those routes.
- [src/test/contracts.test.ts](src/test/contracts.test.ts) reads the API's and the dealer app's files and fails when any of these drift; the deploy runs it.

## Env

`.env` is the production build: `VITE_API_BASE_URL` (the shared API) and `VITE_DEALER_APP_URL` (where dealer accounts are sent, and where Terms and Privacy live). `.env.development` points at a local API on 8081 and the dealer app on 8080. Personal overrides go in `.env.development.local` (gitignored).

## Gotchas

- Tailwind only generates classes it finds as literal strings: never build a class name at runtime (`` `btn-${variant}` `` rendered unstyled buttons once); map to literal names.
- The fixed mobile "Публикувай свободни места" bar must stay outside the `.page-enter` wrapper: a transformed ancestor turns `position: fixed` into "fixed to that ancestor".
- React passes a nested dialog's `cancel` event up the component tree: the editor panel checks `event.target` so Esc on the delete confirmation does not also close the panel.
- On Windows, run `npm test` from a path with an upper-case drive letter (`D:\...`). Started from `d:\...`, Vitest loads two copies of itself and every suite fails with "failed to find the current suite".
- Editing `messages.ts` or `i18n.tsx` while `npm run dev` runs can leave the page blank with "useI18n must be used inside LanguageProvider" (hot reload makes a new context under the mounted provider): reload the page.
- Never read `window`, `localStorage` or `matchMedia` during render without a guard; tests run in jsdom (`src/test/setup.ts` stubs `matchMedia`, `scrollTo` and `scrollIntoView`).
