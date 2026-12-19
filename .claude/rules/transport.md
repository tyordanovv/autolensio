---
paths:
  - "services/api/**/transport/**"
  - "services/api/**/*Carrier*"
  - "services/api/**/*Transport*"
  - "services/api/**/*Trip*"
  - "services/api/**/SupportedCountries*"
  - "services/api/**/SecurityConfig*"
  - "services/api/**/DealerApiAccess*"
  - "services/api/**/AppProperties*"
  - "services/api/**/db/migration/V37__*"
  - "services/api/**/db/migration/V38__*"
  - "services/api/**/db/migration/V45__*"
  - "services/api/**/db/migration/V46__*"
  - "services/api/**/db/migration/V47__*"
---

# Transport: carrier accounts, trips, loads, dealer search

The load board between dealers and car-transport carriers. Carriers use their own app (`apps/carrier`, tovar.autolensio.com) to post trips and see dealers' loads, the ones on their routes first; dealers post loads (`/transport`) and search carriers' trips (`/transport/trips`) in the dealer app, which shows each load the trips that fit it. The deal itself (price, pickup, payment) happens off-platform, by phone: the platform stops at revealing a contact.

## Accounts and access

- `users.account_type` (V37) is `DEALER` (every account before V37) or `CARRIER`, and becomes `ROLE_DEALER` / `ROLE_CARRIER`. Carriers carry `company_name`, `company_city`, `company_eik` (optional) and `phone`, and `carrier_verified`, which only an admin sets (`PATCH /api/admin/carriers/{userId}/verified`, after checking the ЕИК and calling).
- **Role gate:** `SecurityConfig.DEALER_API` (`/api/dashboard`, `/api/cars`, `/api/analytics-configurations`, `/api/dealer`, `/api/market`, `/api/system`) requires `DEALER` or `ADMIN`. Without it a carrier token could read the analytics, and every query would count as analytics usage. **A new dealer-product path must be added to `DEALER_API`.** `DealerApiAccessTest` pins the gate for each prefix.
- Shared by both account types: `/api/auth/**`, `/api/users/**` (profile, email preferences). Carrier only: `/api/carrier/**` (`@PreAuthorize("hasRole('CARRIER')")`). Dealer only: `/api/transport/**` (`hasRole('DEALER')`).
- Each app refuses the other's accounts at sign-in, from `AuthResponse.account_type`: the carrier app with a link to the dealer app, the dealer app with `CARRIER_ACCOUNT` and a link to tovar. No token is stored in the wrong app.

## Trips (V38)

- `transport_trips` plus ordered `transport_trip_stops`: position 0 is the origin, the last position the destination, anything between a transit stop where the carrier can load or unload. `free_spots` is what the carrier keeps current; `price_per_car` NULL means negotiable.
- **Capacity and pause (V46):** `capacity` is how many cars the transporter holds (1..20, default `TransportTrip.DEFAULT_CAPACITY` 8; existing rows got `GREATEST(8, free_spots)`), so the app can draw the truck and say "от 8 на автовоза"; `free_spots <= capacity` is checked in the domain and by a DB constraint. A save without a capacity keeps the trip's own, grown to the free spots if needed. `active` (default true) is the card's "Активен" switch: a paused trip keeps everything else but is left out of dealer search (`isSearchable`) and fits no load (`TransportLoad.fitsTrip`). An edit keeps a paused trip paused.
- `TransportTrip` validates: at least 2 stops, every country in `SupportedCountries` (37 codes, mirrored by the carrier app's `SUPPORTED_COUNTRIES`), a non-blank city of at most 100 characters, `0 <= free_spots <= capacity`, capacity 1..20, price null or `>= 0`. `SaveTripRequest` also requires the date to be today or later.
- Carrier endpoints (`CarrierTripController`, owner-scoped): `GET /api/carrier/trips` (all of the carrier's trips, past ones included, by date), `POST` (201), `PUT /{id}` (both take an optional `capacity`), `DELETE /{id}` (204), `PATCH /{id}/free-spots` (`{freeSpots}`: the app's stepper, sent debounced), `PATCH /{id}/active` (`{active}`: pause or resume).
- Every save rewrites the stops: `TransportTripCommandAdapter.save` deletes them and inserts them again. That delete must be the bulk `@Modifying` query in `TransportTripStopJpaRepository.deleteByTripId`. A derived `deleteBy…` only removes rows at flush, after the new IDENTITY inserts, so every edit and every free-spots change hit `uq_transport_trip_stop_position` and returned 500. `TransportTripPersistenceIT` pins this; like every `*IT`, it only runs when named (`services/api/CLAUDE.md`).
- `PUT /api/carrier/profile` (`CarrierProfileService`, `User.withCarrierCompany`): a new company name or ЕИК drops `carrier_verified`, because the label vouched for one specific company, and the response says `verificationReset: true`; a new city or phone keeps it; case and spacing changes count as the same company.

## Dealer search

- `GET /api/transport/trips?from=BG&to=DE&after=` (`SearchTripService`): a trip matches when the `from` country sits at an earlier stop than the `to` country (`TransportTrip.matchesRoute`), which is how groupage carriers work. `from` and `to` are each optional (blank counts as absent): with only `from`, any trip that leaves that country; with neither, the whole board. `after` defaults to today, and a past date counts as today. Only trips still on the board (`isSearchable`: active, a free spot, departing today or later), ordered by `TransportTrip.SOONEST_FIRST` (departure, then the one posted first), the order every trip list uses. Countries only, no cities. Matching runs in Java over upcoming trips, not in SQL: the volume is tiny, and it is easier to test.
- `POST /api/transport/trips/{id}/contact` returns the carrier's company, phone and email and writes a `transport_contact_reveals` row: the demand signal for the whole feature, as `user_analytics_usage` is for model queries. A trip no longer on the board (paused, full or departed) is 404 like a missing one, so a dealer whose results went stale can't reach a carrier who stopped taking cars; the dealer app says so and refreshes.
- Unverified carriers' trips are still listed; wherever a dealer sees one, it must say whether the company is checked.

## Loads (V45, "Товари" / "Заявки")

- `transport_loads`: the cars a dealer wants moved: `from_country`/`from_city`, `to_country`/`to_city`, a pickup window `pickup_from`..`pickup_to`, `price_per_car` (NULL = no price stated, carriers make an offer). `closed_at` is set by "Намерих превоз": a closed load is hidden from carriers but kept, with its reveals, as the demand signal. `TransportLoad` validates like trips (`SupportedCountries`, cities ≤ 100, window in order, price ≥ 0); a closed load can't be edited (400).
- **Car lines (V47):** the cars are ordered rows of `transport_load_cars` (`position`, `description` free text ≤ 120, optional `car_year` 1950..next year, `car_count` ≥ 1, `drivable`), one per model, so one load can be "3 × VW Golf 8 and 2 × BMW X5". At least one line and at most `TransportLoad.MAX_CAR_COUNT` (20) cars in all; `getCarCount()` adds the lines up. V47 moved each existing load's `car_description`/`car_year`/`car_count` into one line and dropped those columns. Like trip stops, every save rewrites the lines: `TransportLoadCommandAdapter.save` deletes them with the bulk `@Modifying` `TransportLoadCarJpaRepository.deleteByLoadId`, then inserts (a derived `deleteBy…` would flush after the inserts and hit `uq_transport_load_car_position`); list queries load the lines of all their loads in one query. `TransportLoadPersistenceIT` pins order, edit, close, lists and the cascade on delete. JSON: `SaveLoadRequest.cars` and `LoadResponse.cars` are `[{description, year, count, drivable}]`, and the response adds `carCount`; there are no single-car fields any more, so the API deploys before both apps.
- **Drivable (V48):** `transport_load_cars.drivable` says whether a line's cars can be driven onto the transporter; false means they have to be winched, which a carrier must know before calling. Every create and edit must answer it for every line (`CarRequest.drivable` is `@NotNull`, and `TransportLoad.validateCars` refuses null, so a missing answer is a 400); the dealer app chooses nothing for the dealer. It is null only on lines saved before V48: the API returns them as they are, carriers see no answer, and the dealer must answer on the next edit. Closing such a load needs no answer.
- **Matching** (`TransportLoad.fitsTrip`, one unit-tested rule, used by both sides: carriers' Заявки and the dealer's trips per load, through `fittingTrips`): the trip is active and has a free spot, `trip.matchesRoute(from, to)` (the same groupage rule as dealer search, countries only), and it departs between `PICKUP_LEAD_DAYS` (3) before `pickup_from` and `pickup_to`. A trip has one date, its departure from the first stop, and the pickup can be days into the route; that is what the lead covers. Narrowed by date in SQL (`findOpenWithPickupOnOrAfter`, partial index on open loads), matched in Java.
- Dealer endpoints (`DealerLoadController`, `/api/transport/loads`, dealer only, owner-scoped): `GET` (open first by pickup, then closed, with `contactRevealCount`), `POST` (201), `PUT /{id}`, `POST /{id}/close`, `DELETE /{id}` (204, reveals cascade), `GET /{id}/trips` (the carriers' trips that fit the load, as `TripResponse`, soonest first; empty once it is closed or its pickup days are over). Every load the dealer endpoints return carries `matchingTripIds` (`TransportLoad.fittingTrips`, soonest first; empty for a closed one), so the card can say how many trips pass by without a request per load; the list fetches upcoming trips once for all loads. Another dealer's load answers 404 like a missing one, as another carrier's trip does: ids are sequential, so any other answer would tell which ids exist.
- Carrier endpoints (`CarrierLoadController`, `/api/carrier/loads`, carrier only): `GET ?scope=routes` (the default) returns only open, unexpired loads that fit one of the carrier's own active upcoming trips with free spots; `GET ?scope=all` returns every open, unexpired load, including those that fit none (empty `matchingTripIds`), and works for a carrier with no trips: the carrier app's "Всички" tab, map and directions chart. Any other scope is 400. Each load carries `matchingTripIds` (soonest first) and `createdAt`. Both scopes share `CarrierLoadService.loads`, so the two lists can't disagree about what fits. `POST /{id}/contact` returns the dealership name (or the dealer's own name: `dealership_name` is only stored for official dealers), the contact person, phone and email, and writes a `transport_load_contact_reveals` row; a closed or missing load is 404.
- Carriers never see a load's reveal count; dealers see it per load ("N превозвачи поискаха контакта ви").

## Emails

- `AppProperties.frontendUrlFor(user)`: carriers' verification, reminder and password-reset links open the carrier app (`app.carrier-frontend-url`, env `APP_CARRIER_FRONTEND_URL`, default `https://tovar.autolensio.com`), dealers' the dealer app. The paths `/verify-email?token=` and `/reset-password?token=` are a contract with both apps.
- Email-preference and unsubscribe links go to the dealer app's token page for everyone; it needs no sign-in, so it works for carriers too.
- Campaigns: `dealersOnly` (the monthly market movers) leaves carriers out of a broadcast. There are no carrier lifecycle emails yet.

## Retention

`DataRetentionJob` deletes trips 24 months after their departure date and loads 24 months after their pickup window ends, with their stops, cars and contact reveals (all `ON DELETE CASCADE`). A new table that refers to trips or loads needs a cascade too, or that delete fails.

## Not built

Alerts when a matching trip or load appears (a carrier sees new loads only by opening Заявки, a dealer new trips only by opening Превоз на коли); city-level matching (both sides match countries only); carrier lifecycle emails. Booking, payments, tracking and ratings are out of scope on purpose (see `docs/STRATEGY.md` §4.6).
