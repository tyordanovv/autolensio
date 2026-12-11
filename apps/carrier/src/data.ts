import { CITIES, type CityId } from "./geo-data"

export type { CityId }

/* Shapes follow the API (services/api, transport_trips + stops): an ordered route,
   a departure date, free spots the carrier keeps current, an optional price per car
   (null = "по договаряне") and the contact-reveal count dealers generate. Requests are
   the demo's take on the dealer/private load side, which has no table yet. */

export type TripStatus = "upcoming" | "transit" | "done"

export interface Trip {
  id: string
  stops: CityId[]
  /** day offsets from today */
  depart: number
  arrive: number
  capacity: number
  free: number
  price: number | null
  /** dealers who revealed this trip's contact */
  reveals: number
  offers: number
  status: TripStatus
  /** in-transit share of the route already driven */
  progress?: number
  visible: boolean
  options: string[]
  createdAt: number
  fresh?: boolean
}

export type RequesterType = "dealer" | "private"

export interface Req {
  id: string
  requester: { type: RequesterType; name: string; city: string; verified?: boolean }
  car: { name: string; year: number; body: string; runs: boolean }
  qty: number
  from: CityId
  to: CityId
  pickFrom: number
  pickTo: number
  /** offered price per car, null = waiting for offers */
  budget: number | null
  postedAt: number
  note: string
  status: "open" | "offered"
  offer?: { price: number; tripId: string | null; at: number }
  fresh?: boolean
}

export const TRIP_OPTIONS = ["Приемам коли не в движение", "Закрит автовоз", "Вземане от адрес", "CMR застраховка"]

export const COUNTRY_NAMES: Record<string, string> = {
  BG: "България",
  DE: "Германия",
  NL: "Нидерландия",
  BE: "Белгия",
  AT: "Австрия",
  IT: "Италия",
  FR: "Франция",
  HU: "Унгария",
  RS: "Сърбия",
  HR: "Хърватия",
}

export const cc = (id: CityId) => CITIES[id].cc
export const cityName = (id: CityId) => CITIES[id].name
export const routeLabel = (stops: CityId[]) => `${cityName(stops[0])} → ${cityName(stops[stops.length - 1])}`

/** The API's groupage rule (TransportTrip.matchesRoute): a stop in the request's
    "from" country is followed, later in the route, by a stop in its "to" country. */
export function routeMatches(stops: CityId[], from: CityId, to: CityId) {
  const a = cc(from)
  const b = cc(to)
  for (let i = 0; i < stops.length; i++) {
    if (cc(stops[i]) !== a) continue
    for (let j = i + 1; j < stops.length; j++) if (cc(stops[j]) === b) return true
  }
  return false
}

type ReqRoute = Pick<Req, "from" | "to" | "pickFrom" | "pickTo">

/** A trip can carry a request when its route matches and it leaves inside the pickup window. */
export function fitsTrip(req: ReqRoute, t: Pick<Trip, "status" | "stops" | "depart">) {
  return t.status === "upcoming" && routeMatches(t.stops, req.from, req.to) && t.depart >= req.pickFrom - 1 && t.depart <= req.pickTo
}

/** Best upcoming trip for a request: the fitting one leaving closest to its pickup date. */
export function matchTrip(req: ReqRoute, trips: Trip[]): Trip | null {
  let best: Trip | null = null
  for (const t of trips) {
    if (!fitsTrip(req, t)) continue
    if (!best || Math.abs(t.depart - req.pickFrom) < Math.abs(best.depart - req.pickFrom)) best = t
  }
  return best
}

const MIN = 60_000

function trip(t: Omit<Trip, "createdAt" | "visible" | "options"> & Partial<Pick<Trip, "visible" | "options">>): Trip {
  return { visible: true, options: [], createdAt: Date.now() - 3 * 86_400_000, ...t }
}

export function initialTrips(): Trip[] {
  return [
    trip({ id: "T-102", stops: ["rotterdam", "dusseldorf", "munich", "sofia"], depart: 3, arrive: 6, capacity: 8, free: 3, price: 650, reveals: 14, offers: 2, status: "upcoming", options: ["CMR застраховка"] }),
    trip({ id: "T-103", stops: ["munich", "vienna", "belgrade", "plovdiv"], depart: 8, arrive: 10, capacity: 8, free: 5, price: null, reveals: 9, offers: 1, status: "upcoming", options: ["Приемам коли не в движение"] }),
    trip({ id: "T-104", stops: ["sofia", "munich"], depart: 12, arrive: 14, capacity: 8, free: 7, price: 380, reveals: 3, offers: 0, status: "upcoming" }),
    trip({ id: "T-101", stops: ["milan", "zagreb", "belgrade", "sofia"], depart: -2, arrive: 1, capacity: 8, free: 0, price: 520, reveals: 11, offers: 3, status: "transit", progress: 0.55, visible: false }),
    trip({ id: "T-099", stops: ["frankfurt", "varna"], depart: -9, arrive: -6, capacity: 8, free: 0, price: 600, reveals: 17, offers: 4, status: "done", visible: false }),
    trip({ id: "T-098", stops: ["brussels", "plovdiv"], depart: -16, arrive: -13, capacity: 8, free: 1, price: 620, reveals: 12, offers: 3, status: "done", visible: false }),
  ]
}

function req(r: Omit<Req, "status" | "postedAt"> & { min: number }): Req {
  const { min, ...rest } = r
  return { ...rest, status: "open", postedAt: Date.now() - min * MIN }
}

export function initialRequests(): Req[] {
  return [
    req({ id: "R-2476", min: 18, requester: { type: "dealer", name: "Авто Ленд София", city: "София", verified: true }, car: { name: "BMW 320d Touring", year: 2019, body: "Комби", runs: true }, qty: 1, from: "munich", to: "sofia", pickFrom: 2, pickTo: 4, budget: 560, note: "Колата е при дилър в покрайнините на Мюнхен. Документите и ключовете са готови." }),
    req({ id: "R-2470", min: 42, requester: { type: "dealer", name: "Авто Груп Пловдив", city: "Пловдив", verified: true }, car: { name: "VW Golf 8 1.5 eTSI", year: 2021, body: "Хечбек", runs: true }, qty: 1, from: "rotterdam", to: "plovdiv", pickFrom: 1, pickTo: 5, budget: 640, note: "Взимане от търговец в Ротердам, платено е. Трябва да пристигне до края на седмицата след това." }),
    req({ id: "R-2466", min: 70, requester: { type: "private", name: "Мария Д.", city: "София" }, car: { name: "Tesla Model 3 Long Range", year: 2022, body: "Седан", runs: true }, qty: 1, from: "amsterdam", to: "sofia", pickFrom: 2, pickTo: 6, budget: 700, note: "Купувам я от частно лице в Амстердам. Батерията е заредена до 80%, има зарядни кабели в багажника." }),
    req({ id: "R-2459", min: 130, requester: { type: "dealer", name: "Премиум Аутос Варна", city: "Варна", verified: true }, car: { name: "Audi A6 Avant 40 TDI", year: 2020, body: "Комби", runs: true }, qty: 1, from: "frankfurt", to: "varna", pickFrom: 6, pickTo: 10, budget: 610, note: "Може и до Бургас, ако е по-удобно - ще я вземем оттам." }),
    req({ id: "R-2455", min: 190, requester: { type: "dealer", name: "Евро Карс Русе", city: "Русе" }, car: { name: "Škoda Octavia Combi 2.0 TDI", year: 2020, body: "Комби", runs: true }, qty: 2, from: "vienna", to: "ruse", pickFrom: 7, pickTo: 12, budget: 480, note: "Две еднакви коли от лизингова компания във Виена. Само заедно." }),
    req({ id: "R-2450", min: 250, requester: { type: "private", name: "Георги П.", city: "София" }, car: { name: "Toyota RAV4 Hybrid", year: 2021, body: "SUV", runs: true }, qty: 1, from: "brussels", to: "sofia", pickFrom: 3, pickTo: 9, budget: null, note: "Чакам оферти. Колата е в Брюксел, мога да я закарам до Кьолн или Ахен." }),
    req({ id: "R-2447", min: 310, requester: { type: "dealer", name: "Карс Бургас", city: "Бургас", verified: true }, car: { name: "Mercedes-Benz GLC 300 4MATIC", year: 2020, body: "SUV", runs: true }, qty: 1, from: "stuttgart", to: "burgas", pickFrom: 4, pickTo: 8, budget: 590, note: "Колата е в дилърски център в Щутгарт. Нужен е закрит автовоз или горен етаж." }),
    req({ id: "R-2441", min: 1500, requester: { type: "dealer", name: "Нордик Авто", city: "Стара Загора" }, car: { name: "Volvo XC60 B5", year: 2020, body: "SUV", runs: true }, qty: 1, from: "hamburg", to: "stara_zagora", pickFrom: 5, pickTo: 12, budget: null, note: "Гъвкави сме за датата. Чакаме оферти за превоз до Стара Загора." }),
    req({ id: "R-2438", min: 1620, requester: { type: "private", name: "Иван С.", city: "Пловдив" }, car: { name: "Fiat 500 1.2", year: 2019, body: "Хечбек", runs: false }, qty: 1, from: "milan", to: "plovdiv", pickFrom: 1, pickTo: 7, budget: 450, note: "Не е в движение - трябва лебедка. Стои в двор в покрайнините на Милано." }),
    req({ id: "R-2433", min: 1900, requester: { type: "dealer", name: "Мотор Сити София", city: "София", verified: true }, car: { name: "Porsche Cayenne", year: 2017, body: "SUV", runs: true }, qty: 1, from: "sofia", to: "munich", pickFrom: 10, pickTo: 15, budget: 420, note: "Продадена на клиент в Мюнхен. Обратен курс към Германия." }),
    req({ id: "R-2429", min: 2900, requester: { type: "dealer", name: "Авто Стил", city: "Велико Търново" }, car: { name: "Opel Astra K Sports Tourer", year: 2018, body: "Комби", runs: true }, qty: 1, from: "salzburg", to: "veliko_tarnovo", pickFrom: 8, pickTo: 14, budget: 470, note: "Взимане от Залцбург. Може и от Линц, ако минавате оттам." }),
    req({ id: "R-2424", min: 3100, requester: { type: "private", name: "Николай К.", city: "Пловдив" }, car: { name: "Renault Clio V", year: 2020, body: "Хечбек", runs: true }, qty: 1, from: "plovdiv", to: "stuttgart", pickFrom: 11, pickTo: 16, budget: null, note: "Местя се в Щутгарт и искам колата с мен. Чакам оферти." }),
    req({ id: "R-2419", min: 4300, requester: { type: "private", name: "Петя М.", city: "София" }, car: { name: "Hyundai Tucson", year: 2021, body: "SUV", runs: true }, qty: 1, from: "lyon", to: "sofia", pickFrom: 4, pickTo: 10, budget: 680, note: "Колата е в Лион. Търся превоз до София до средата на месеца." }),
  ]
}

/** Requests that arrive while the demo is open, to show the board is live. */
export const LIVE_REQUESTS: { delay: number; req: Omit<Req, "postedAt" | "status"> }[] = [
  {
    delay: 7000,
    req: { id: "R-2481", requester: { type: "dealer", name: "Мотор Сити София", city: "София", verified: true }, car: { name: "BMW X5 xDrive40i", year: 2021, body: "SUV", runs: true }, qty: 1, from: "munich", to: "sofia", pickFrom: 2, pickTo: 5, budget: 600, note: "Колата е при дилър в Мюнхен, документите са готови. Предпочитаме горен етаж." },
  },
  {
    delay: 38000,
    req: { id: "R-2484", requester: { type: "private", name: "Даниела В.", city: "Варна" }, car: { name: "Mazda CX-5 2.5", year: 2020, body: "SUV", runs: true }, qty: 1, from: "dusseldorf", to: "varna", pickFrom: 2, pickTo: 6, budget: 620, note: "Купена от частно лице в Дюселдорф. Може да я оставят на паркинг по пътя." },
  },
]

/** Dealers revealing a carrier's contact, the API's demand signal (transport_contact_reveals). */
export const LIVE_REVEALS: { delay: number; tripId: string; dealer: string }[] = [
  { delay: 18000, tripId: "T-102", dealer: "Авто Ленд София" },
  { delay: 52000, tripId: "T-103", dealer: "Карс Бургас" },
]

/** Contact reveals per day, last 7 days (oldest first) and the week before, for the trend. */
export const REVEALS_7D = [3, 2, 5, 4, 3, 6, 3]
export const REVEALS_PREV_WEEK = 17
