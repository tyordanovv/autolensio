# Emails: what we send, what was fixed, what is left

Status as of 2026-10-18 (branch `feat/email-lifecycle` in this repo and in `login-anchor`).

This follows the two-step marketing + UX review of every email the product sends. The review's
headline: dealers got almost nothing after signing up, the only recurring email linked to a 404
and misquoted its own numbers, every email broke on phones, and email clicks lost their
destination at the login screen. Everything in "Fixed" below is implemented and covered by tests;
"Left" is deliberately not built yet.

## Every email we send today

| Email | Trigger | Category | Sender | Sent at most |
|---|---|---|---|---|
| Verify your email (dealer / dealer with storefront / carrier variants) | Registration, or login while unverified | Transactional | Autolensio | per request |
| Verification reminder #1 / #2 | Unverified 24h / 72h after signup (≥48h apart), signups ≤7 days old | Transactional | Autolensio | once each |
| New password link | Forgot password | Transactional | Autolensio | per request |
| Password changed (with Sofia time) | Password change or reset | Transactional | Autolensio | per change |
| Your cars are in the Garage | First successful storefront import | Transactional | Autolensio Гараж | once per dealer |
| We could not load your cars | Failed import (or a scan with 0 listings) | Transactional | Autolensio Гараж | once per day |
| Storefront nudge #1 | Verified ≥1 day ago, empty garage, verified ≤14 days ago | Service | Autolensio | once |
| Storefront nudge #2 (personal note) | 3 days after #1, garage still empty — **off by default** | Service | personal sender | once |
| Monthly market movers | Draft generated on the 1st, sent by an admin; dealers only | Marketing | Autolensio | monthly |
| Monthly "Пазарни сигнали" | Draft generated after the month's first market-signal run (or by an admin), sent by an admin; dealers only | Marketing | Autolensio | monthly |
| Free-form admin campaigns | Admin | Marketing | Autolensio | — |
| Consumer valuation report (sell / buy / no data) | Landing-page form | Consumer | Autolensio | per request (15-min cooldown) |
| Team alerts: new registration, import done / failed | Registration, first import or a failure | Internal | Autolensio | — |

Rules every automated email follows (enforced in `TrackedEmailSender`): consent is checked per
category (service mail needs `users.service_notifications`, marketing needs
`users.marketing_consent`), each email is logged in `lifecycle_emails` and never sent twice, and
service emails are capped at 2 per user per rolling 7 days. Transactional mail is never capped.

## Fixed

### Quick wins

- **Market-movers CTA 404.** It linked to `/dashboard`, which login-anchor never had. It is now a
  button to `/garage`, and login-anchor redirects `/dashboard` → `/` for campaigns already sent.
- **Market-movers numbers.** The email said "N listings have sat over X days", taking X from the
  single oldest listing. It now says "47 of 312 listings (15%) have sat over 90 days". The
  fastest seller is ranked by **median** days (was the mean) over at least **20** sales (was 8).
  The long-stayer is ranked by stale **share** (it was the raw count, so the most-listed model won
  every month) and needs at least 30 live listings. The closing line comparing one model's typical
  figure with another model's extreme is gone.
- **Carriers no longer get the market campaign** (`SendAdminEmailCommand.dealersOnly`).
- **Password emails** rewritten in the "Вие" voice, without "/а" gender slashes or "Моля, не
  отговаряй". "Password changed" now states when it happened and links to a reset. Every email
  has a **Reply-To** (`app.mail.reply-to`, default `support@autolensio.com`).
- **Preheader** on every email; **no-break spaces** in every number (`EmailFormat`), so
  "23 900 €" never wraps; **current year** in the footer instead of a hard-coded 2026.
- **Login keeps the full destination.** `Login.tsx` returned to the path only, dropping
  `?minPs=…` filters and every other query. It now keeps path + query + hash.
- **UTM tags on every link**, and the consumer CTA goes to `/kupuvam` (with a dealer cross-sell to
  `/za-avtokashti`) instead of the bare homepage.

### Next items

1. **New mobile-friendly layout** (`EmailBrand`). Fluid card (`max-width:600px`) with an Outlook
   ghost table, dark-mode classes on every coloured element, an accessible button (5.6:1 contrast,
   VML for Outlook, full-width on phones), `role="presentation"` tables, the logo as decoration
   next to a live-text wordmark, and the footer inside the card. Every template was rebuilt on it.
   All of them were rendered and checked at 375px: no sideways scroll, and dark mode works.
2. **Deliverability.** A plain-text part on every email (generated from the HTML by
   `HtmlToText`), and RFC 8058 one-click `List-Unsubscribe` + `List-Unsubscribe-Post` headers on
   service and marketing mail, backed by `POST /api/public/email-preferences/unsubscribe`. The
   footer prints the company identity from `app.mail.legal.*` — **blank until the company details
   exist** (see decisions).
3. **Separate consent.** `users.service_notifications` (V40, opt-out, default on) sits next to
   `marketing_consent`. Both are on `/api/users/me`, both preferences endpoints and the profile
   page. Footer "Отписване" links switch off one list on arrival, with an undo.
4. **Garage deep links + post-verify redirect.** `/garage?import=1` opens the import dialog and
   `/garage?car=imported:{id}` scrolls to and highlights a car (a toast says so if the car is
   gone). Verification answers with `next_path`: `/garage` when a storefront import started,
   `/garage?import=1` otherwise. A reused link answers 409 `EMAIL_ALREADY_VERIFIED`, and the page
   says "already verified" instead of "verification failed".
5. **Verification variants + reminders.** The email speaks to a dealer, a dealer whose storefront
   import starts on verification, or a carrier. Reminders go out at 24h and 72h, each with a fresh
   link.
6. **Import-done email.** On the first successful import: counts (at market / well over market /
   sitting long) and the one car most worth a look. Priority is STUCK, then OVERPRICED, then
   UNDERPRICED; the normal haggling range is never flagged, and a € gap is shown only on a
   sold-based band. A failure email has a retry link. The team gets an alert for both.
7. **Send log, activity, click tracking.** `lifecycle_emails` (V40) logs each automated send with
   a tracking token. Every dashboard link carries `et=<token>`; login-anchor reports it once
   (`POST /api/public/email-tracking/{token}/click`) and strips it and the UTMs from the address
   bar. Admin campaigns got `clicked_at` the same way. `users.last_seen_at` is written at most
   hourly from the JWT filter: use it, not `last_login_at`, for "is this dealer still active".
8. **Two storefront nudges.** #1 is the HTML example card (no images, because abv.bg blocks them).
   #2 is a plain personal note asking for the link by reply, behind
   `app.lifecycle.founder-nudge-enabled`. It is backed by
   `POST /api/admin/dealers/{userId}/storefront-import`, so whoever reads the reply can run the
   import, and the dealer then gets the normal "your cars are in the Garage" email.

## Left

### Needs more research before building

- **"Car went STUCK" alert.** Open questions: how long a STUCK verdict must hold before alerting
  (2 nightly snapshots was proposed), the per-car and per-user caps, and whether to fold it into
  a digest. Verdicts are not stored today, so this needs a nightly `garage_verdict_snapshots` job
  first. It may only use fields `GarageBenchmarkView` really returns: the step-1 prototype quoted
  price-bucket sell times nothing computes.
- **Sold / reserved notice.** "Продадена" vs "свалена от mobile.bg" vs "капарирана" must be
  worded so a plain delist is never called a sale. Also open: when it stands alone and when it
  belongs in a digest.

### Not started

- **Weekly garage digest** (the highest-impact email in the review) with a 10% holdout. It needs
  the verdict snapshots above.
- **Re-engagement** after 14 days (data-led) and 30 days (personal). The `last_seen_at` it keys
  on now exists.
- **30-day "remember me"** (refresh token), so email clicks hit the login wall less often.
- **Consumer follow-ups** ("Следи цената"). Blocked: consumer leads have no opt-in. Needs an
  unticked checkbox on the market-insights-hub form plus consent storage.
- **Carrier lifecycle emails.** Blocked: login-anchor has no carrier UI to land on.
- **Personalised market movers** ("В Гаража имате 23 коли — 2 застояли").
- **Admin-fe campaign presets** still use their own unbranded design. Wrap them in `EmailBrand`,
  or add a "branded shell" toggle.
- **market-insights-hub:** prefill `/kupuvam?make=&model=` from the report CTA, and name the sender
  plus a spam-folder hint on the form's success screen.
- **Registration "check your email" screen:** drop "и след това влезте" (verification signs you
  in), and add a resend button.

## Decisions needed (not code)

- **Company legal details** for the footer: name, ЕИК, address (`MAIL_LEGAL_COMPANY_NAME`,
  `MAIL_LEGAL_EIK`, `MAIL_LEGAL_ADDRESS`). They are still `{{TODO}}` in login-anchor's `terms.ts`.
- **Reply-To inbox.** Every email now invites a reply. Confirm `support@autolensio.com` is read,
  or set `MAIL_REPLY_TO`.
- **Personal sender** for nudge #2 and the campaign sign-off: `MAIL_PERSONAL_FROM_ADDRESS`,
  `MAIL_PERSONAL_FROM_NAME`, `MAIL_SIGNATURE_NAME` (default "Екипът на Autolensio"). The Zoho
  account must be allowed to send as that address. Only switch on
  `LIFECYCLE_FOUNDER_NUDGE_ENABLED` once someone answers those replies within a day.
- **Legal review of marketing consent.** The registration box is pre-ticked and V34 set every
  existing account to consenting; a pre-ticked box is not valid consent under GDPR. The service
  notifications switch is now separate, so marketing can safely become opt-in.

## Deploying

- Backend first (Flyway V40), then login-anchor. The current login-anchor keeps working against
  the new API, but footer "Отписване" links, `next_path` and click capture only pay off once the
  new frontend is live.
- **Any machine with a copy of production users must set `LIFECYCLE_EMAILS_ENABLED=false`** —
  otherwise the scheduled reminders and nudges email real people. The import-finished emails are
  event-driven and not covered by that switch.
- The first deploy does not email the existing user base: reminders only chase unverified signups
  from the last 7 days, and nudges key on `email_verified_at`, which is empty for everyone verified
  before V40.
