---
paths:
  - "services/api/**/application/email/**"
  - "services/api/**/adapter/out/email/**"
  - "services/api/**/service/lifecycle/**"
  - "services/api/**/*Email*"
  - "services/api/**/Lifecycle*"
  - "services/api/**/HtmlToText*"
  - "services/api/**/BestSeller*"
  - "services/api/**/RegisterUserService*"
  - "services/api/**/RegisterRequest*"
  - "services/api/**/VerificationReminder*"
  - "services/api/**/RegistrationNotification*"
  - "services/api/**/ImportOutcomeNotifier*"
  - "services/api/**/StorefrontNudge*"
  - "services/api/EMAILS.md"
  - "services/api/**/db/migration/V33__*"
  - "services/api/**/db/migration/V40__*"
---

# Email: consent, terms acceptance, campaigns, lifecycle

## Email consent, terms acceptance, and campaign opt-out

`users` (V33) carries `marketing_consent`/`marketing_consent_updated_at` (opt-in to admin campaign emails, set from the registration form's `marketingConsent` checkbox — checked by default, so opting out is an explicit uncheck rather than an explicit opt-in; `RegisterRequest.marketingConsentOrDefault()` also treats a missing value as consent, for older clients. V34 backfilled every pre-existing account to `true` to match), `terms_accepted_at`/`terms_version` (NULL for accounts created before this was tracked), and a stable `unsubscribe_token` (backfilled for every existing user, generated in `User.create()` for new ones — long-lived and reused across every send, unlike `admin_email_recipients.tracking_token` which is per-message). `RegisterUserService` rejects registration (400) when the client's `acceptedTermsVersion` doesn't match `app.legal-terms-version` — this **must stay identical to the dealer app's `TERMS_VERSION`** (`apps/dealer/src/lib/legal.ts`) and the carrier app's (`apps/carrier/src/lib/legal.ts`), the same cross-repo-contract pattern as `StorefrontUrls.normalize`/`normalize_storefront_url`. `UserProfileResponse` (`/api/users/me` and `/all`) exposes all four consent/terms fields, so admins see opt-in status on the users listing for free, plus `storefrontUrl` (null until the dealer's first successful import) so the admin listing can show which accounts have inventory connected.

New `users` columns (consent or otherwise) must go through the `User` model and both `UserEntityMapper` directions — see `.claude/rules/users.md`.

`AdminEmailController` is the only bulk-email tool in the app, so every send it makes — `sendToAllActive` or an explicit `recipientUserIds` list — is treated as a campaign and filtered by `marketing_consent` in `AdminEmailService.resolveRecipients` (an explicit but opted-out recipient is silently dropped, not an error; zero consented recipients after filtering does 400). `dealersOnly` on the command (set by the monthly market-movers campaign) also drops carrier accounts from a `sendToAllActive` broadcast. `AdminEmailDispatcher` batch-fetches each pending recipient's `unsubscribeToken` (`UserQueryPort.findByIds`, avoiding N+1) and hands every message to `EmailDelivery.forRecipient` (token substitution, `et=` click tag on dashboard links, open pixel, `List-Unsubscribe` header). Bodies built on `EmailBrand` carry their own footer with the `{{unsubscribeToken}}` placeholder; free-form admin HTML, which has none, still gets the plain unsubscribe footer appended.

**Two consent switches (V40):** `marketing_consent` (campaigns, market news) and `service_notifications` (product notifications about the user's own garage and onboarding; opt-out, default `true`). They are independent: turning one off never touches the other, and each `*_updated_at` only moves when its value actually changes. Transactional mail (verification, password, import outcome) needs neither.

Three ways to change consent: `PATCH /api/users/me/email-preferences` (authenticated, for the dealer's own `/profile` settings), the public, unauthenticated `GET`/`PATCH /api/public/email-preferences?token=...` (the link target from the email footer — `EmailPreferencesController` → `ManageEmailPreferencesUseCase`), and `POST /api/public/email-preferences/unsubscribe?token=&list=marketing|service`, the RFC 8058 one-click target named in the `List-Unsubscribe` header (POST-only, so link scanners prefetching GETs can't opt anyone out). PATCH bodies take `marketingConsent` and/or `serviceNotifications`; null means unchanged, so older marketing-only clients still work. All return the same `EmailPreferencesResponse` shape (`email`, `marketingConsent`, `marketingConsentUpdatedAt`, `serviceNotifications`, `serviceNotificationsUpdatedAt`). Unlike the tracking pixel, an unknown token here 404s instead of silently no-opping — the visitor needs to know the link is dead.

## Email lifecycle (`application/email/`, `application/service/lifecycle/`)

`EMAILS.md` lists every email, what each is for, what was fixed in the 2026-10 review and what is deliberately left. This section is the code-level contract.

**One layout, one formatter.** Every template is built from `EmailBrand` (fluid `max-width:600px` card with an Outlook ghost table, preheader, dark-mode token classes, VML button, footer inside the card) and every number from `EmailFormat`. Rules that came out of rendering bugs: an element that sets an inline `background`/`color` must also carry its token class (`tile`, `t-ink`, …) or it stays light in dark mode; numbers are glued to their units with U+00A0 — concatenate with a `String`, never the `char` (`25 + NBSP` is int arithmetic, which shipped "185дни" once); no fixed-width tables outside the `<!--[if mso]>` ghost. Deployment values (links, logo, footer legal line) come from `EmailContext`; `app.mail.legal.*` prints only when all three parts are set.

**Voice.** Dealers and carriers get "Вие" (it is also gender-neutral, which removes the old "поискал/а" slashes); consumers get "ти". No email says "don't reply": every one goes out with `Reply-To: app.mail.reply-to`, and footers invite replies.

**Categories decide consent and footer** (`EmailCategory`): TRANSACTIONAL (no consent, no unsubscribe), SERVICE (`service_notifications`), MARKETING (`marketing_consent`), CONSUMER (the one-off valuation report). SERVICE and MARKETING carry RFC 8058 `List-Unsubscribe` headers and a footer whose links contain the literal `{{unsubscribeToken}}`, which the sender substitutes per recipient. `SmtpEmailAdapter` sends every message multipart/alternative with a text part generated from the HTML (`HtmlToText`), and resolves `EmailMessage.Sender` (DEFAULT / GARAGE "Autolensio Гараж" / PERSONAL) to configured addresses.

**`TrackedEmailSender` is the only path for automated email to a user.** In order: consent for the category, then dedupe on `lifecycle_emails (user_id, email_type, dedupe_key)` (V40, unique; the key is "1"/"2" for numbered emails or a date for at-most-daily ones), then a cap of `app.lifecycle.max-service-emails-per-week` (2) SERVICE emails per rolling week, then personalize (`EmailDelivery.forRecipient`), send synchronously, log. A failed send is not logged, so the next run retries; it never throws, because its callers are schedulers and event listeners.

**Click and open tracking.** The log row's `tracking_token` (and, for admin campaigns, `admin_email_recipients.tracking_token`) feeds the open pixel and an `et=<token>` added to every dashboard link. Links point straight at the dashboard (no redirect hop); the dealer app (`apps/dealer`) posts the token once to `POST /api/public/email-tracking/{token}/click` and strips `et`/`utm_*` from the URL. `AdminEmailService.trackOpen/trackClick` try the lifecycle log first, then admin recipients — one token space, unknown tokens ignored silently.

What sends what:
- **Verification** (`EmailTemplates.emailVerification(user, link)`) has three variants: dealer, dealer whose storefront import starts on verification, and carrier. Verify, reminder and password-reset links start at `AppProperties.frontendUrlFor(user)`: carriers' open the carrier app (`app.carrier-frontend-url`), everyone else's the dealer app. `VerificationReminderService` (auth module, hourly) re-sends a fresh link at 24h and 72h (≥48h after the first) to unverified signups ≤7 days old.
- **Verify endpoint** answers with `next_path` (`/garage` when a pending storefront import starts, `/garage?import=1` for other dealers, none for carriers). A used token on a verified account is 409 `EMAIL_ALREADY_VERIFIED`, never a fresh session; the link alone must not be a reusable login.
- **Verification and reset tokens are stored hashed** (V50, `TokenHash`), so a copy of the database can't verify an account or reset a password. Only the token `create()` returns has the link's value: build the link there. `DataRetentionJob` deletes tokens 7 days after they expire.
- **Import outcome.** `DealerOfferImportService` publishes `DealerImportFinished` (a Spring event, so the car module does not depend on lifecycle). `ImportOutcomeNotifier` sends "your cars are in the Garage" on the **first** success only — counts plus one highlighted car (STUCK, then OVERPRICED, then UNDERPRICED; BELOW/ABOVE_MARKET is the normal haggling range and never flagged; a € gap only on a SOLD band) — a retry email on failure at most once a day, and team alerts to `app.notifications.new-registration-recipients`. A storefront scan that finds 0 listings counts as a failure.
- **Storefront nudges** (`StorefrontNudgeService`, daily 10:00 Sofia): #1 a day after verification for dealers with an empty garage (no storefront, nothing pending, no import running or failed, no manual cars), verified ≤14 days ago; #2, a personal plain note asking for the link by reply, 3 days later and only with `app.lifecycle.founder-nudge-enabled`. Whoever answers runs `POST /api/admin/dealers/{userId}/storefront-import` (status: `GET` on the same path), which fires the normal import-done email.
- **Market movers** (`BestSellerEmailTemplates`): medians over ≥20 sales; long-stayer by stale *share* over ≥30 live listings (`analytics.market-movers.min-active-count`); CTA `/garage`. Never reintroduce a single-listing extreme (the old `maxDaysListed`) into the copy.

`email_verified_at` (V40) keys the nudges and is null for anyone verified before it existed, which, with the age windows, keeps a deploy from emailing the existing user base. **`LifecycleEmailJob` is switched off with `app.lifecycle.enabled=false` (env `LIFECYCLE_EMAILS_ENABLED`) — set that on any machine whose database holds real users**, such as a local copy of prod. Event-driven import emails are not covered by the switch.

Not built yet, on purpose: STUCK alert and sold notice (need research and a nightly verdict-snapshot table), weekly digest, re-engagement, consumer follow-ups (no consent captured), carrier lifecycle (the carrier app exists, carrier lifecycle emails don't). See `EMAILS.md`.

## Configuration

Mail and lifecycle knobs: `app.mail.{from-address,from-name,garage-from-name,reply-to,personal-from-address,personal-from-name,signature-name,logo-url}` and `app.mail.legal.{company-name,eik,address}` (all env-overridable, see application.yml), plus `app.lifecycle.{enabled,max-service-emails-per-week,founder-nudge-enabled}`.
