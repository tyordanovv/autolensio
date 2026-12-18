# DESIGN.md - Autolensio за превозвачи (tovar.autolensio.com)

The source of truth for how the carrier app looks and moves. `src/index.css` (tokens and component classes) and `tailwind.config.ts` are projections of it; if they drift, this file wins.

## Context (from discovery)

- Artifact type: SaaS app, mobile first, with an onboarding/auth flow in front.
- Positioning: utilitarian. Same brand as the landing site (market-insights-hub) and the dealer app.
- Audience: owners and dispatchers of small car-transport companies in Bulgaria and the Balkans, often on a phone, sometimes in a cab at night. Not designers, not patient with forms.
- Primary action: post a trip ("Публикувай свободни места"), then keep its free spots current with one tap.
- Reference layout: the carrier demo at voz-demo.autolensio.com (same brand tokens). The app takes its frame, trip card, editor panel and requests page (the list, the map of where loads start, the directions chart), and leaves out what has no live data or goes against the strategy: offers sent through the app (the deal is by phone), private sellers, "проверена" dealers, KPI tiles.
- Adjectives: calm, exact, quick, trustworthy, plain-spoken.
- Visual word translations:
  - calm: paper ground, one accent, hairlines instead of shadows, motion that settles rather than bounces.
  - exact: tabular figures everywhere, condensed display type for dates and counts, a route drawn as a rail rather than described.
  - quick: big targets (48px buttons, 44px stepper), the stepper on the list itself, defaults that are usually right (a strip of the next 21 days, BG preselected, 1 spot).
  - trustworthy: nothing claims more than is live; "Скоро" on anything that isn't.
  - plain-spoken: sentence case, "ти" (short and direct, like the demo), no jargon, no icons standing in for words.
- Aesthetic essence: calm dispatch ledger.
- Single-minded proposition: my trips, my free spots, at a glance.
- References: the carrier demo (ink sidebar, tear-off date blocks, the route as a line of stations, the transporter with its free bays); the landing site's ink band and condensed figures; printed timetables. Avoid the generic dashboard (KPI tiles with made-up numbers, an icon per nav item) and the logistics-startup look (stock trucks, map-everywhere, orange). One map, on Заявки, where it answers "where are the cars".
- Mode: both, following the phone (`prefers-color-scheme`). Density: balanced on the list, airy in forms.
- Constraints: React 18 + Tailwind 3, WCAG 2.2 AA, Bulgarian first (Cyrillic shapes matter), no icon library, no decorative imagery.

## Aesthetic

- Direction: bespoke, "market instrument" brand of the landing site, laid out like the carrier demo: an ink frame (the sidebar on wide screens, a top bar on phones, the band on the sign-in screens) around paper and white cards on hairlines.
- Defining trait: structure is carried by type, 1px rules, the route line and the transporter drawing. No shadows, no icon set.
- Signature moves: **the route line** and **the transporter.** Every trip card draws its route across as a line of stations: origin a hollow ink ring, stops along the way small grey dots, destination solid signal blue, the line itself blue. Beside it, a side-on car transporter with as many bays as the trip's transporter holds (`capacity`, half on each deck, an odd one below): free spots are dashed blue bays with a plus, filling from the top deck's rear, the rest carry a car; a car drives on or off as the stepper moves. In the editor the same nodes run down the form and fill blue through the unbroken run of completed stops ("laying track"). On the sign-in band the vertical rail lists the app's three steps, all lit; a step that is not live yet would be dashed, hollow and marked "Скоро".

## Typography

- Display: Sofia Sans Condensed (Lettersoup) | Google Fonts | OFL. Headings, dates, counts (`.figure`), weight 650, tracking -0.005em to -0.01em at most.
- Body: Sofia Sans (Lettersoup) | Google Fonts | OFL. Copy and UI, 400/600.
- Wordmark only: Manrope 800, subset to the letters of "autolensio".
- No mono, no tracked-out capitals. `<html lang="bg">` switches on the native Bulgarian Cyrillic forms.
- Scale: Major Third (1.25) from 16px, with 18 and 22 as in-between steps for card titles.

| step | size | line-height | use |
|------|------|-------------|-----|
| band | clamp(32px, 6vw, 40px) | 1.15 | sign-in band headline |
| h1 (`.page-title`) | clamp(32px, 5vw, 48px), weight 700 | 1.05 | page title, under a 14px muted eyebrow |
| figure | 28px | 1 | free-spots count in the stepper |
| card | 22px | 1.15 | trip title on a card ("Ротердам → София"); the editor panel's title is 26px bold |
| date block | 26px figure, 11px weekday and month | 1 | the tear-off date on a card (20px in the editor's day strip) |
| h2 | 18 to 20px | 1.15 | section titles (profile, editor) |
| body | 16px | 1.5 | text, inputs (16px stops iOS zoom) |
| small | 14px | 1.45 | hints, meta, relative day |

- Numerals: `font-variant-numeric: tabular-nums` on `body`, so dates, spots and prices line up.

## Color

- Strategy: the brand's own palette, not a new one. Warm paper and near-black navy carry everything; one saturated signal blue is the only hue, used for the primary action, the destination node, the rail fill and selection. A "Скоро" annotation is an outlined tag, never a second colour. Red appears only on destructive actions and errors.
- Distribution: about 70 neutral (paper, white cards, ink text) / 20 ink / 10 blue.
- Palette, light (role -> OKLCH | hex; tokens in `index.css` are the HSL equivalents):
  - bg: oklch(97.9% 0.002 85) | #F9F8F6
  - surface (card): oklch(100% 0 0) | #FFFFFF
  - fg: oklch(20.6% 0.023 260) | #111822
  - muted: oklch(94.9% 0.004 85) | #EFEEEB
  - muted-fg: oklch(47.8% 0.030 260) | #535E6E
  - border (hairline): oklch(89.7% 0.007 85) | #DFDCD8
  - input (control edge, 3:1): oklch(60.3% 0.026 260) | #788291
  - accent: oklch(51.4% 0.231 262) | #0C56E9
  - accent-fg: oklch(100% 0 0) | #FFFFFF
  - accent-soft: oklch(94.9% 0.022 264) | #E7EEFE
  - error / destructive: oklch(50.5% 0.188 27) | #B81E1E
  - band (ink): oklch(20.1% 0.029 264) | #0F1624, signal on band oklch(69.9% 0.144 263) | #6E9CF7
  - success / warning: not used as colours. Success is the toast's blue node plus text; there is no warning state.
- Dark mode overrides:
  - bg oklch(18.1% 0.024 264) | #0C121D, surface oklch(22.3% 0.029 264) | #141B29, muted oklch(26.4% 0.031 264) | #1D2534
  - fg oklch(96.8% 0.005 248) | #F2F5F8, muted-fg oklch(75.4% 0.026 257) | #A5B0C0
  - border oklch(32.9% 0.027 260) | #2D3543, input oklch(56.3% 0.039 260) | #68768D
  - accent oklch(64.3% 0.175 263) | #5188F6 with dark text oklch(18% 0.027 264) | #0B111E
  - error oklch(67.4% 0.172 23) | #EE6363 with dark text

## Spacing, radius, shadow

- Spacing base: 4px (Tailwind scale). Tight inside a group (label to input 6px, stop rows 12px), generous between groups (24 to 32px), a page header 32px above content.
- Radius: two values. `--radius-control` 8px (buttons, inputs, chips, tags), `--radius-card` 12px (cards, dialog). The stepper buttons and rail nodes are circles because they are dials and stations, not cards.
- Shadow approach: defined edge. Cards are white on paper with a 1px hairline; no drop shadows anywhere except the native dialog backdrop.

## Layout and composition

- Frame: on `lg` a fixed ink sidebar, 14rem: the logo with "за превозвачи" in signal blue; Моите курсове (with the upcoming count), Заявки (with the number of loads on the carrier's routes), Профил; the next trip (title, short date, relative day, the eight bays as small squares); the company card at the bottom (monogram, name, "✓ Проверен превозвач" or "Очаква проверка"). Below `lg` an ink top bar with the logo and Курсове / Заявки / Профил (a little less link padding under 400px, so the three fit on a 360px phone). Content max width 86rem (the demo's 1376px), forms 36rem.
- Trips page: eyebrow "Свободни места", the big title, one line of intro, the primary "+ Публикувай свободни места" on the right; a Предстоящи / Приключили switch with counts; the cards. The verification notice shows to unverified carriers on every size.
- Spacing rhythm: as above, tight within, loose between.
- Signature layout move: the trip card, from `md` two columns. Left: the date block, the title (origin → destination, a link into the editor, which holds copy, way back and delete too), "Тръгва пт, 18 дек, **след 3 дни**", the route line, the price ("650 € на кола" or "по договаряне"). Right, on a muted panel (22rem): the transporter, then "Свободни места / от 8 на автовоза" ("Пълен" at 0) beside the large stepper. A hairline footer, as in the demo: "**4** коли чакат по маршрута" (the figure blue when above 0), a contact-reveal count when there is one, then the "активен" switch, "Заявки по курса →" (Заявки filtered to the trip) and the quiet danger "Изтрий" behind the usual confirmation. Paused, the left column drops to 60% with a "На пауза" tag and the footer says "На пауза: не получава заявки". On phones the footer takes two rows: cars waiting with "Изтрий", then the switch with "Заявки по курса →". The stepper sits on the list, not behind an edit screen. Finished trips are a single quieter row (date block at 60%, title, "Тръгна …", Обратен курс / Копирай като нов курс).
- Loads page (Заявки, `/loads`), laid out like the demo's requests screen: eyebrow "Товари от автокъщи", the title "Заявки за превоз", one line saying how many run along the carrier's trips and that the deal is agreed by phone, the secondary "+ Публикувай свободни места" on the right. A toolbar: the `.segmented` tabs "По курсовете ми N" / "Всички N", search ("Град, кола, автокъща": accents folded, a known city found by any of its names, country names in both languages) and the order (Най-нови / Най-висока цена / Най-скоро вземане). A second row of filters: Курс, Откъде, Накъде (only countries loads actually use), "Само с цена", "Изчисти филтрите" when any is on, and the count. All of it lives in the address (`lib/loadFilters.ts`), so a trip card can link to `?trip=:id`. The list is one card with a header row (Заявител и кола / Маршрут / Цена) and a row per load: the "Автокъща" tag, the dealer, a blue "нова" tag for its first day and, when some of its cars don't run, the ink "Не е в движение" ("2 не са в движение" when only some); the car with year and count (a load of several models: the models, comma separated, and the total); a compact route with country codes; "● по курса пт, 18 дек" in blue or "извън курсовете ти" in grey, then the pickup window; the price right-aligned over "предлага" / "на кола", or "без цена" over the load's age. The car is the row's link; hovering or focusing a row points it out on the map. Beside the list from `lg`, sticky, the ink panel "Откъде тръгват": the map, its legend, and "Направления, брой коли", the five busiest country pairs as bars, the share on the carrier's trips in signal blue. On phones the rows stack and the map is left out. A row opens the load in a side panel (`?load=:id`): the dealer, a map card with Вземане / Доставка, the car lines (model, year, "в движение" or the ink "Не е в движение", "× 3"; left out only for a single line posted before dealers were asked), Брой / Цена / Публикувана, "Курсовете ти по пътя" (each fitting trip with its date block and bays) or, when none fits, "+ Публикувай курс за тази заявка" (`/trips/new?load=:id`), and the contact: "Покажи контакта" in the footer, then the name, the phone (`tel:`) and email, with "Обади се" in the footer. Empty states say why: no upcoming trip with free spots (with the publish button and "Виж всички N заявки"), nothing on the routes yet ("Виж всички N заявки"), nothing at all, or nothing matching the filters (with "Изчисти филтрите").
- Editor: a panel over the list (a child route of /trips), full screen on phones, 38rem from the right on `md`+. Header: eyebrow ("Нов курс" / "Курс"), title, close ×. Body: route, the day strip (next 21 days, weekends shaded, chosen day ink) with "Друга дата" for later days, free spots with a large transporter, price with a "по договаряне" switch, and "Места на автовоза" (a stepper, 1 to 20, remembered from the carrier's latest trip), which redraws the transporter and caps the free spots. `?load=:id` starts the draft from a load: its pickup and delivery cities, its first pickup day, room for its cars, no price. Footer: the route and date so far ("Варна → Щутгарт · нд, 20 дек") and the primary button, which counts ("Публикувай 4 свободни места").
- Mobile: a fixed bottom bar holds "+ Публикувай свободни места" within thumb reach (outside the page's transformed wrapper so it never jumps); on `md`+ the button moves into the page header. On phones the route line names only its ends; the stops between are read to screen readers.
- Sign-in screens: desktop splits into the ink band (brand, rail of steps) and the form; phones get a compact band above the form.
- Breakpoints: sm 480, md 768, lg 1024. Mobile first.

## Components and states

- Buttons: ranked, one primary per screen. Primary (filled blue), secondary (outlined, ink text), small (`.btn-small`, 40px, hairline outline: card actions), quiet (text with underline on hover), danger (filled red, only inside the delete confirmation; the entry point is a quiet danger link). States: hover only where hover exists (`hoverOnlyWhenSupported`), press scale 0.97, focus ring, disabled at reduced opacity, loading with a spinner and the label kept.
- Inputs: real labels above, hints below, errors below in red text with `aria-invalid` and `aria-describedby`; validation on submit, then live while correcting. Native `<select>` with a CSS-drawn chevron. City inputs offer a datalist of common cities.
- Free-spots stepper: 44px round minus/plus drawn in CSS, the count as a 28px figure that rolls up or down (180ms) on change, an `output` with `aria-live`. On the trip card it is the large size, as in the demo: 48px buttons, a 34px figure. At 0 the card shows a "Пълен" tag.
- Chips: the language switch; `aria-checked` turns it blue. Day chips (`.day-chip`, 48×68px) and the segmented switches (`.segmented`: Предстоящи / Приключили, По курсовете ми / Всички, each with a count) turn ink when chosen (`aria-pressed`), as in the demo.
- Switch: `.switch`, a native checkbox with `role="switch"`, the knob a background dot (no pseudo-elements on inputs). Used for "по договаряне", which empties and disables the price, and for "активен" on a trip card, which pauses the trip.
- Tags: outlined, small, sentence case; "Автокъща" and "На пауза" are the plain grey tag, "нова" the blue one; "Не е в движение" (cars that have to be winched on, a fact a carrier must not miss) the ink outline; "Скоро" (nothing carries it at the moment) is a dashed outline.
- Overlays: native `<dialog>` (`showModal`) only. The editor panel (`.sheet`): Esc or the backdrop closes it by going back to /trips. The load panel on Заявки, the same sheet: closing goes back if it was opened from the list, otherwise it drops `?load` from the address. On the map, a hover card (pointer only, `aria-hidden` like the map; the list carries the same facts) clamped inside the map. The delete confirmation, opened from inside the panel: focus goes to "Отказ", Esc closes only it (the panel ignores a cancel that is not its own), the browser returns focus to the trigger. No popovers.
- Toasts (sonner, top centre): ink background, a rail node as the status mark (blue for done, red for failed, grey for info).
- Empty: "Публикувай първия си курс" with an example route line, dimmed (Пловдив to Мюнхен), and the primary button.
- Loading: a quiet spinner while the session is checked and while the trips list first loads; refetches keep the content on screen.
- Error: a plain sentence and "Опитайте пак"; field errors from the API are mapped onto the fields.
- Focus ring: `box-shadow: 0 0 0 2px bg, 0 0 0 4px ring`, follows the radius, visible on every surface.

## Motion

- Duration scale: fast 140ms (colour, press), normal 200ms (page enter, dialog, a bay cross-fading), slow 320ms (the editor panel, `--ease-sheet`: 2rem in from the right on `md`+, 1rem up on phones); rail fill 700ms after 200ms, destination node lights at 800ms; card highlight after save 1600ms.
- Easing: `--ease-out` cubic-bezier(0.22, 1, 0.36, 1) for everything that enters; `--ease-sheet` cubic-bezier(0.32, 0.72, 0, 1) reserved.
- What animates: transform and opacity only (the rail fill is a `scaleY`). Motion is used for: a page settling in (6px rise + fade), the stepper digit roll (direction follows + or -), the transporter's bays cross-fading, the rail filling as stops complete, the saved trip's card flashing soft blue once (again on every save), the dialog scaling in, the editor panel sliding in.
- The transporter, as in the demo: a car loaded on drives in from the left (30 units) and settles with a slight overshoot (spring, 450ms, bounce 0.15), the free bay it replaces shrinks away; a car unloaded drives off to the right and fades, and the free bay pops in from 85%. Free bays breathe (opacity to 0.55 and back, 2.6s): the one repeating animation in the app, because a free bay is the thing for sale. On the map, the load pointed at draws its way as a dashed line whose dashes flow toward the delivery city (900ms loop), only while pointed at.
- Not animated: list reordering, form fields, anything repeated many times a minute beyond the stepper's 180ms roll.
- Reduced motion: every animation becomes a fade or nothing (the cars only fade, the bays stop breathing, the dashes stop flowing); the spinner pulses opacity instead of spinning. Motion's `MotionConfig reducedMotion="user"` covers the stepper.

## Iconography

- Set: none. Marks are drawn in CSS where a glyph is unavoidable: the stepper minus/plus, the close ×, the select chevron, rail nodes, the toast status node. Text characters where the demo uses them: "+" before "Публикувай свободни места", "→" after "Промени", "✓" before "Проверен превозвач". Words do the rest.

## Imagery and illustration

- Mode: two schematics. The transporter (`components/Truck.tsx`, inline SVG drawn in the theme's tokens, so it follows dark mode) draws the trip's own capacity (V46), so the bays and "от 8 на автовоза" are both facts. The map (`components/LoadsMap.tsx`, Заявки only): Europe as the demo's dot grid (61 rows of 75, `lib/geo.ts`, with the demo's conic projection, so cities sit where the demo puts them), on the ink band; the carrier's trips as signal-blue lines with a soft glow, the dots along them lit; loads as pins (blue on the carrier's trips, grey otherwise). Cities come from a small gazetteer of Bulgarian, English and local names; an unknown city sits near its country's middle. It zooms to what it shows. Plus the route line.
- Avoid: maps anywhere but Заявки, stock trucks or drivers, decorative illustration, and any figure without live data behind it (offers, KPI tiles).

## Dark mode

- Designed, not inverted. Base bg L 18%, surface L 22%, muted L 26%: elevation by lightness. Text off-white (L 97%), not pure white.
- Accent shifts lighter (L 64%) and carries dark text; error shifts lighter likewise. Borders sit above the surface (L 33%).
- `theme-color` meta follows the mode (#F8F7F5 / #0C111C).

## Accessibility

- Contrast: every text pair AA in both modes, checked numerically; danger button 6.47:1 light, 5.89:1 dark. Input edges meet 3:1.
- Focus: always visible (ring above). Dialog traps and returns focus; adding a stop focuses its country, removing one returns focus to the previous city.
- Keyboard: everything is native buttons, links, inputs and selects; no custom widgets needing ARIA keyboard handling.
- Targets: 48px buttons, 44px stepper and chips.
- Colour independence: rail roles differ by fill (solid, hollow, blue) and by text; "Пълен" and "Скоро" are words, not colours; errors are text.
- Structure: one `h1` per page; the sign-in band's headline is a styled paragraph so it doesn't precede the page `h1`. Stop rows are labelled groups.

## Tokens (source of truth)

```css
:root {
  --font-sans: "Sofia Sans", ui-sans-serif, system-ui, sans-serif;
  --font-display: "Sofia Sans Condensed", "Sofia Sans", ui-sans-serif, sans-serif;

  --background: oklch(97.9% 0.002 85);   /* #F9F8F6 */
  --card: oklch(100% 0 0);
  --foreground: oklch(20.6% 0.023 260);  /* #111822 */
  --muted: oklch(94.9% 0.004 85);
  --muted-foreground: oklch(47.8% 0.030 260);
  --border: oklch(89.7% 0.007 85);
  --input: oklch(60.3% 0.026 260);
  --primary: oklch(51.4% 0.231 262);     /* #0C56E9 */
  --primary-foreground: oklch(100% 0 0);
  --primary-soft: oklch(94.9% 0.022 264);
  --destructive: oklch(50.5% 0.188 27);
  --band: oklch(20.1% 0.029 264);
  --band-signal: oklch(69.9% 0.144 263);

  --radius-control: 0.5rem;
  --radius-card: 0.75rem;

  --duration-fast: 140ms;
  --duration-normal: 200ms;
  --duration-slow: 320ms;
  --ease-out: cubic-bezier(0.22, 1, 0.36, 1);
  --ease-sheet: cubic-bezier(0.32, 0.72, 0, 1);
}

@media (prefers-color-scheme: dark) {
  :root {
    --background: oklch(18.1% 0.024 264);
    --card: oklch(22.3% 0.029 264);
    --foreground: oklch(96.8% 0.005 248);
    --muted: oklch(26.4% 0.031 264);
    --muted-foreground: oklch(75.4% 0.026 257);
    --border: oklch(32.9% 0.027 260);
    --input: oklch(56.3% 0.039 260);
    --primary: oklch(64.3% 0.175 263);
    --primary-foreground: oklch(18% 0.027 264);
    --primary-soft: oklch(23.8% 0.044 263);
    --destructive: oklch(67.4% 0.172 23);
    --band: oklch(23.2% 0.033 264);
  }
}
```

- Adapter: Tailwind 3 with HSL triplets in `src/index.css` (`hsl(var(--x))` in `tailwind.config.ts`), the same convention as the landing site so values compare at a glance. Component classes (`.btn-*`, `.input`, `.chip`, `.tag-*`, `.stepper-btn`) live in `@layer components`. Tailwind only generates classes it can find as literal strings: never build one at runtime (`btn-${variant}`); map to literal class names instead.

## Cards and surfaces

- Cards: white (dark: surface) on paper, 1px hairline, 12px radius, 16px side padding (20px from `sm`), no shadow. No cards inside cards: inside a trip card, sections are separated by a hairline rule.

## Slop audit

- Date: 2026-12-10 | Result: pass after fixes.
- Tells checked and absent: Inter/Roboto/system primary face, indigo or violet, gradients, glassmorphism, icon tiles, shadow plus hairline on one element, radius over 16px on cards, pulsing dots, bounce easing, stock or AI imagery, tracked caps, em dashes in copy.
- Fixed during the build: the secondary and danger buttons rendered unstyled (class names built at runtime, dropped by Tailwind); the trips aside sat 28px below the list (header moved above the grid); the mobile bottom bar sat inside a transformed wrapper and jumped (moved out); the band headline was an `h2` before the page `h1` (now a paragraph); the stop rows used `<legend>` outside a fieldset (now labelled groups); copy implied dealers can already search trips (reworded, nothing dealer-facing is live).
- Accessibility gate: pass (contrast, focus, keyboard, targets, colour independence, reduced motion).
- 2026-12-16, two deliberate exceptions, both the demo's and both on the transporter: a loaded car settles with a slight overshoot (spring, bounce 0.15, not a bounce easing anywhere else), and free bays breathe slowly. Both stop under reduced motion.

## Changelog

- 2026-12-18: dealers find trips in the dealer app (Курсове на превозвачи), drawn with this app's trip card, route rail and transporter, so copy that said they "will" find carriers is now in the present tense, and "На пауза" says dealers don't see a paused trip. Nothing in this app's layout changed.
- 2026-12-16 (latest): dealers say whether each car line is drivable (V48). Rows carry the ink "Не е в движение" tag when some cars don't run; the load panel lists every line with its answer.
- 2026-12-16 (later): a load can hold several models (V47). Заявки rows name every model with the total; the load panel lists the lines above its facts. The dealer app took over this design language (tokens, type, ink sidebar, cards, the side-panel editor) in its own "Вие" voice.
- 2026-12-16: closer to the demo. Trip cards: the transporter draws the trip's capacity (new, set in the editor), cars drive on and off, free bays breathe, the large stepper with "от 8 на автовоза", and the demo's footer (cars waiting, the "активен" pause switch, "Заявки по курса →", "Изтрий"). Заявки: "По курсовете ми" / "Всички" (every open load, from the API's `?scope=all`), search, order and filters in the address, the table rows, the ink map panel with the directions chart, and the load panel with "Публикувай курс за тази заявка". Content width 52rem → 86rem. The demo's offers, private sellers and "проверена" stay out.

- 2026-12-15 (later): loads from dealers are live. Заявки became a real page and a sidebar link with a count; trip cards link to the loads that fit them; the "Скоро" panel and tag are gone.
- 2026-12-15: laid out like the carrier demo (voz-demo.autolensio.com): ink sidebar / top bar, the trip card with date block, route line and transporter, Предстоящи / Приключили, the editor as a side panel with a day strip and a "по договаряне" switch, page titles at 48px. Copy moved from "Вие" to "ти". Nothing dealer-side from the demo was taken over.
- 2026-12-10: first version, with the app: route rail as the signature move, tokens shared with the landing site, designed dark mode, motion scale.
