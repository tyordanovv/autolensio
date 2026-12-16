# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with the dealer app, `apps/dealer` in the Autolensio monorepo. Commands below run from this folder; deploys go through `.github/workflows/deploy-dealer.yml` at the repo root. The API it talks to is `services/api`.

## Commands

```bash
npm run dev          # start dev server
npm run build        # production build
npm run lint         # ESLint
npm run test         # run tests once (vitest)
npm run test:watch   # vitest in watch mode
npx vitest run src/path/to/file.test.ts  # run a single test file
```

## Architecture

**Stack:** React 18, Vite, TypeScript, Tailwind CSS, shadcn/ui (Radix), TanStack Query v5, React Router v6, i18next.

**Path alias:** `@/` maps to `src/`.

### Auth flow

`AuthContext` (`src/contexts/AuthContext.tsx`) is the single source of truth for auth state. JWT is stored in `localStorage` under key `car_analytics_token`. All authenticated API calls must go through `authFetch` (exported from `AuthContext`) — it clones the response and auto-triggers logout + toast when the server returns `JWT_EXPIRED`. Never use raw `fetch` for authenticated requests. Sign-in responses also carry a `refresh_token` (API sessions, `services/api/CLAUDE.md` → Security), which this app ignores for now, so a dealer signs in again when the 24-hour token runs out; the carrier app's `src/lib/api.ts` is the pattern to adopt.

**Google sign-in.** `GoogleSignInButton` (`src/components/auth/`) loads Google Identity Services and renders Google's own button (popup mode) when `VITE_GOOGLE_CLIENT_ID` is set, and nothing otherwise. That id must equal the backend's `app.google.client-id`. `googleSignIn` (AuthContext) posts the ID token to `/auth/google`: an existing account starts the session; `REGISTRATION_REQUIRED` puts `Login.tsx` into its normal two-step register form with Google's name/email pre-filled, the email read-only and no password fields, then `googleRegister` creates the account and starts the session right away (no verification email) and navigates to `next_path`. A Google-only account has `hasPassword: false` on `/users/me`; Profile then offers "set a password" (a reset-link email) instead of change-password. Google's popup needs the hosting not to send `Cross-Origin-Opener-Policy: same-origin`.

**Carrier accounts** belong to the carrier app (`apps/carrier`, tovar.autolensio.com). `startSession` refuses a response with `account_type: 'CARRIER'` before storing anything (`AuthApiError`, code `CARRIER_ACCOUNT`), so it covers password login, Google sign-in and email verification; `Login.tsx` and `VerifyEmail.tsx` then link to `CARRIER_APP_URL` (`src/lib/config.ts`, env `VITE_CARRIER_APP_URL`, default `https://tovar.autolensio.com`).

`ProtectedRoute` wraps all non-login routes and redirects to `/login` with `{ from: location }` in state; after login the user is sent back to the original URL — pathname **plus query and hash** (`Login.tsx`), because email deep links carry their meaning in the query (`/analytics/…?minPs=…`, `/garage?car=…`).

### Email links

Every link in our emails lands here, so a few URLs are contracts with the backend's email templates (see [services/api/EMAILS.md](../../services/api/EMAILS.md)):

- `captureEmailClick()` (`src/lib/emailTracking.ts`) runs in `main.tsx` before the router mounts: it posts the `et=<token>` click beacon once, then strips `et` and `utm_*` from the address bar, so the URL ProtectedRoute remembers (and anything the dealer shares) is clean.
- `/garage?import=1` opens the import dialog; `/garage?car=imported:{id}` or `manual:{id}` scrolls to and rings that car (toast if it is gone). Both params are consumed once and removed.
- `/verify-email` follows the verify response's `next_path` (`/garage` or `/garage?import=1`) and treats 409 `EMAIL_ALREADY_VERIFIED` as success ("already verified"), not as a failure.
- `/email-preferences?token=…` shows two independent switches (Гараж notifications = `serviceNotifications`, market news = `marketingConsent`); with `&action=unsubscribe&list=marketing|service` it switches that list off on arrival and offers an undo.
- `/dashboard` redirects to `/` — old market-movers campaigns linked there.

### API layer

- **Base URL:** controlled by `VITE_API_BASE_URL` (`.env` holds the production value; `.env.local` is gitignored and used for local overrides — defaults to `http://localhost:8081/api`). The resolved value is exported as `API_ROOT` from `src/lib/config.ts`.
- All requests include the header `'ngrok-skip-browser-warning': 'true'` (required for the backend tunnel).
- Fetchers live in `src/services/dashboardApi.ts` and are consumed via TanStack Query hooks in `src/hooks/useDashboard.ts`. Add new endpoints there following the same pattern.
- `staleTime` is 5 min for dashboard data, 24 h for car generations (rarely changes).

### Pages & layout

Authenticated pages are wrapped in `DashboardLayout` which renders `AppSidebar`. The sidebar handles navigation, language toggle, and logout.

Page routes:
- `/` → Dashboard (KPI cards + sold performance table)
- `/analytics` → Analytics (CarSearch picker → navigates to AnalyticsDetail)
- `/analytics/:make/:model/:generation` → AnalyticsDetail (filtered charts for one generation)
- `/details/:id` → Details
- `/transport` → Transport (Превоз на коли): post a load (a car to move: city and country at both ends, a pickup window, the car, an optional price per car) and manage them (Активна / Изтекла / Затворена, how many carriers revealed the contact, "Намерих превоз" closes, Изтрий deletes). Every carrier sees it in the carrier app, those whose trips fit it first (`.claude/rules/transport.md`). Dealers cannot search carriers' trips yet: nothing here may suggest they can. Form logic and the country list are in `src/lib/transportLoads.ts`; `TRANSPORT_COUNTRIES` must equal the API's `SupportedCountries`, and `transportLoads.test.ts` reads the Java file to check it.

### i18n

Two locales: `bg` (default) and `en`, defined in `src/i18n/bg.ts` and `src/i18n/en.ts`. The active language is persisted in `localStorage` under `'app-language'`. When adding UI strings, add keys to both files simultaneously.

### Legal documents

Terms and Privacy Policy live in `src/content/legal/` as structured data (one `LegalDocument` per language), rendered by `LegalDocumentPage` at the public routes `/terms` and `/privacy`. Text still awaiting a lawyer is written as `{{TODO: ...}}` inside the content and rendered highlighted; `isDraft: true` puts a "pending legal review" banner on the page.

`TERMS_VERSION` (`src/lib/legal.ts`) is sent as `acceptedTermsVersion` when a user registers, and the backend stores it as the record of acceptance. Bump it whenever the Terms change materially, and keep it in sync with the `version` field in `src/content/legal/terms.ts`, the API's `app.legal-terms-version` and the carrier app's `TERMS_VERSION` (`apps/carrier/src/lib/legal.ts`), in the same commit. The carrier app links to this app's `/terms` and `/privacy`.

### UI components

All shadcn/ui primitives are in `src/components/ui/` and should not be edited directly. Custom components go in `src/components/` or `src/components/layout/` / `src/components/dashboard/`.
