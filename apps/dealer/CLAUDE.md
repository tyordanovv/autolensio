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

`AuthContext` (`src/contexts/AuthContext.tsx`) is the single source of truth for auth state. All authenticated API calls must go through `authFetch` (exported from `AuthContext`) with `getAuthHeaders()`; never use raw `fetch` for them.

**Sessions** (`src/lib/session.ts`, ported from the carrier app's `src/lib/api.ts`). `localStorage` holds the access token (`car_analytics_token`), the user (`car_analytics_user`), the `refresh_token` (`car_analytics_refresh_token`) and when the access token runs out (`car_analytics_token_expires_at`). `authFetch` renews the session through `POST /auth/refresh` a minute before the access token runs out, and when the API refuses the token with a 401 `JWT_*` it renews and sends the request once more; it puts the current token in the request's `Authorization` header, so a caller's headers from before a renewal still work. One renewal at a time, across tabs too (a Web Lock), and each refresh token works once (API sessions, `services/api/CLAUDE.md` → Security). A refused refresh (400/401) ends the session: storage cleared, one toast, `SessionExpiredError`, and `ProtectedRoute` sends the dealer to `/login`. An API that can't be reached or answers 5xx keeps the session (`RenewalUnavailableError`). A session stored before this, with no refresh token, ends at its first 401 as it always did. Logout sends the refresh token to `POST /auth/logout`.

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

Authenticated pages are wrapped in `DashboardLayout`: the ink `AppSidebar` (words, no icons; a signal-blue rule on the current page; the count of open loads next to Превоз; the account card at the bottom, whose menu holds theme, language, the tours and logout) is always open from `md`, and below `md` it opens as a sheet from the ink top bar's "Меню". There is no page header: each page starts with its own `.page-title`.

Page routes:
- `/` → Dashboard (KPI cards + sold performance table)
- `/analytics` → Analytics (CarSearch picker → navigates to AnalyticsDetail)
- `/analytics/:make/:model/:generation` → AnalyticsDetail (filtered charts for one generation)
- `/details/:id` → Details
- `/transport` → Transport (Превоз на коли, "Моите заявки"), laid out like the carrier app's trips: loads as cards (date block, the way as a route line, the price; on the right the cars drawn one per car with the lines listed; a footer with how many carriers revealed the contact, "Намерих превоз", Копирай, Изтрий), an Активни / Приключили switch, expired loads dimmed with "Нови дати". A load holds up to 20 cars as lines (model, optional year, how many, and whether they are drivable, which the dealer must answer with Да / Не and nothing is preselected: V47, V48, `.claude/rules/transport.md`); the card tags the lines that aren't with "Не е в движение". The editor is a side panel named in the address: `?new=1`, `?edit=:id` (an expired load gets new days; a closed one opens as a copy), `?copy=:id`; closing goes back if it was opened from the list. Inside it: the route rail with country selects and city suggestions, a 21-day strip (two taps make a window, `pickPickupDay`) plus date inputs, the car lines with steppers, the price. Every carrier sees a load in the carrier app, those whose trips fit it first; the card's footer says how many carriers' trips fit it (`matchingTripIds`, the API's `TransportLoad.fittingTrips`) and links to them (`/transport/trips?load=:id`). Form logic, the country list and city suggestions are in `src/lib/transportLoads.ts`, dates in `src/lib/transportDates.ts` (ported from the carrier app); `TRANSPORT_COUNTRIES`, `MAX_CAR_COUNT` and the description limit must equal the API's, and `transportLoads.test.ts` reads the Java files to check them. Components are in `src/components/transport/`.
- `/transport/trips` → TransportTrips (Превоз на коли, "Курсове на превозвачи"; `TransportHeader` holds the page's h1 and the two tabs for both pages): the carriers' trips still on the board, soonest first (`GET /transport/trips`), filtered from the address: `?from=&to=&after=` (countries from `TRANSPORT_COUNTRIES`, either one empty for any country; `after` only a day after today), or `?load=:id` for the trips that fit one of the dealer's open loads (`GET /transport/loads/:id/trips`; a load that no longer exists toasts and falls back to the search). Above the list, a button per open load opens its trips. A trip card (`TripCard`) shows the departure, the route as a line of stops (`StopsLine` in `RouteLine.tsx`), the transporter with its free spots (`Transporter`, the carrier app's truck), the price or "по договаряне", and the carrier with a checked / not checked tag (the API rule: an unverified carrier is listed but labelled). "Покажи контакта" reveals the phone and email (`POST /transport/trips/:id/contact`, which the API counts as demand) and keeps them in the query cache; a 404 there means the carrier paused it, filled it or left, so the card says so and both lists refresh. An empty search links to a new load with its countries filled in (`/transport?new=1&from=&to=`). Address parsing, types and display helpers are in `src/lib/transportTrips.ts`; its test reads `TripResponse`, `TripStopResponse` and `TripContactResponse` so a renamed API field fails it.

### i18n

Two locales: `bg` (default) and `en`, defined in `src/i18n/bg.ts` and `src/i18n/en.ts`. The active language is persisted in `localStorage` under `'app-language'`. When adding UI strings, add keys to both files simultaneously.

### Legal documents

Terms and Privacy Policy live in `src/content/legal/` as structured data (one `LegalDocument` per language), rendered by `LegalDocumentPage` at the public routes `/terms` and `/privacy`. Text still awaiting a lawyer is written as `{{TODO: ...}}` inside the content and rendered highlighted; `isDraft: true` puts a "pending legal review" banner on the page.

`TERMS_VERSION` (`src/lib/legal.ts`) is sent as `acceptedTermsVersion` when a user registers, and the backend stores it as the record of acceptance. Bump it whenever the Terms change materially, and keep it in sync with the `version` field in `src/content/legal/terms.ts`, the API's `app.legal-terms-version` and the carrier app's `TERMS_VERSION` (`apps/carrier/src/lib/legal.ts`), in the same commit. The carrier app links to this app's `/terms` and `/privacy`.

### Design

The dealer app follows the carrier app's design language ([apps/carrier/DESIGN.md](../carrier/DESIGN.md)): warm paper and white hairline cards with no shadows, the ink band for the sidebar and the phone top bar, signal blue as the one accent, Sofia Sans for text and Sofia Sans Condensed for titles and figures (`index.html`), tabular figures. The tokens (shadcn's names, the carrier's values) and the shared component classes (`.page-title`, `.figure`, `.card`, `.btn` and its variants, `.btn-small`, `.btn-quiet`, `.input`, `.select-wrap`, `.field-*`, `.tag`, `.segmented`, `.day-chip`, `.stepper-btn`, `.sheet`, motion with reduced-motion fallbacks) live in `src/index.css`; Tailwind keeps only class names it finds written out, so never build one at runtime. The copy keeps the formal "Вие" voice (the carrier app says "ти"). The theme follows the device until the dealer picks one in the account menu (`app-theme`). Side panels are native modal `<dialog>`s (`components/transport/Sheet.tsx`): everything outside is inert while one is open, Radix portals and toasts included, so use native controls inside and show errors in the panel.

### UI components

All shadcn/ui primitives are in `src/components/ui/` and should not be edited directly. Custom components go in `src/components/` or `src/components/layout/` / `src/components/dashboard/`.
