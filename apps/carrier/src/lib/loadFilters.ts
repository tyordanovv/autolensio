import { cityNames } from "./geo";
import { isOnMyRoutes, type Load } from "./loads";

/*
 * Заявки's filters, kept in the address so a filtered list survives a reload and the back button,
 * and so a trip card can link straight to its loads (/loads?trip=12). Pure functions: the page
 * only reads and writes URLSearchParams.
 */

export type LoadScope = "routes" | "all";
export type LoadSort = "newest" | "price" | "pickup";

export interface LoadFilters {
  scope: LoadScope;
  q: string;
  sort: LoadSort;
  /** Only loads that fit this trip. */
  trip: number | null;
  from: string | null;
  to: string | null;
  /** Only loads with a stated price. */
  priced: boolean;
}

export const DEFAULT_FILTERS: LoadFilters = {
  scope: "routes",
  q: "",
  sort: "newest",
  trip: null,
  from: null,
  to: null,
  priced: false,
};

const SORTS: readonly LoadSort[] = ["newest", "price", "pickup"];
const country = (value: string | null) => (value && /^[A-Za-z]{2}$/.test(value) ? value.toUpperCase() : null);

export function readFilters(params: URLSearchParams): LoadFilters {
  const trip = Number(params.get("trip"));
  const sort = params.get("sort") as LoadSort | null;
  return {
    scope: params.get("scope") === "all" ? "all" : "routes",
    q: params.get("q") ?? "",
    sort: sort && SORTS.includes(sort) ? sort : "newest",
    trip: Number.isInteger(trip) && trip > 0 ? trip : null,
    from: country(params.get("from")),
    to: country(params.get("to")),
    priced: params.get("priced") === "1",
  };
}

/** Defaults are left out, so a plain /loads stays plain. The open load (`load`) is kept. */
export function writeFilters(filters: LoadFilters, base?: URLSearchParams): URLSearchParams {
  const params = new URLSearchParams();
  const open = base?.get("load");
  if (open) params.set("load", open);
  if (filters.scope !== "routes") params.set("scope", filters.scope);
  if (filters.q.trim()) params.set("q", filters.q);
  if (filters.sort !== "newest") params.set("sort", filters.sort);
  if (filters.trip !== null) params.set("trip", String(filters.trip));
  if (filters.from) params.set("from", filters.from);
  if (filters.to) params.set("to", filters.to);
  if (filters.priced) params.set("priced", "1");
  return params;
}

/** Any filter beyond the tab and the order: worth a "clear" link. */
export const hasNarrowing = (f: LoadFilters) => f.q.trim() !== "" || f.trip !== null || !!f.from || !!f.to || f.priced;

/** Lower case without accents, so "munchen" finds "München" and "skoda" finds "Škoda". */
const fold = (text: string) =>
  text
    .toLowerCase()
    .normalize("NFD")
    .replace(/\p{M}/gu, "");

/**
 * The loads to list, in order. `countryNames` turns a code into the names a carrier might type
 * ("Германия", "Germany"), so "германия" finds every German pickup; a known city is found by any of
 * its names, so "munich" finds a load the dealer wrote as "Мюнхен".
 */
export function applyFilters(
  loads: readonly Load[],
  filters: LoadFilters,
  countryNames: (code: string) => string[] = () => [],
): Load[] {
  const words = fold(filters.q).split(/\s+/).filter(Boolean);
  const shown = loads.filter((load) => {
    if (filters.trip !== null) {
      if (!load.matchingTripIds.includes(filters.trip)) return false;
    } else if (filters.scope === "routes" && !isOnMyRoutes(load)) return false;
    if (filters.from && load.fromCountry !== filters.from) return false;
    if (filters.to && load.toCountry !== filters.to) return false;
    if (filters.priced && load.pricePerCar === null) return false;
    if (words.length > 0) {
      const haystack = fold(
        [
          ...cityNames(load.fromCountry, load.fromCity),
          ...cityNames(load.toCountry, load.toCity),
          ...load.cars.map((car) => car.description),
          load.dealerName ?? "",
          load.dealerCity ?? "",
          load.fromCountry,
          load.toCountry,
          ...countryNames(load.fromCountry),
          ...countryNames(load.toCountry),
          ...load.cars.map((car) => (car.year ? String(car.year) : "")),
        ].join(" "),
      );
      if (!words.every((word) => haystack.includes(word))) return false;
    }
    return true;
  });
  return shown.sort(comparator(filters.sort));
}

function comparator(sort: LoadSort): (a: Load, b: Load) => number {
  switch (sort) {
    case "price":
      // Highest price first; loads without a price after every priced one, soonest pickup among them.
      return (a, b) =>
        (b.pricePerCar ?? -1) - (a.pricePerCar ?? -1) || a.pickupFrom.localeCompare(b.pickupFrom) || a.id - b.id;
    case "pickup":
      return (a, b) => a.pickupFrom.localeCompare(b.pickupFrom) || a.pickupTo.localeCompare(b.pickupTo) || a.id - b.id;
    case "newest":
      return (a, b) => b.createdAt.localeCompare(a.createdAt) || b.id - a.id;
  }
}

export interface Direction {
  from: string;
  to: string;
  /** Cars wanted from `from` to `to`, all loads. */
  cars: number;
  /** Of those, cars on loads that fit one of the carrier's trips. */
  onRoute: number;
}

/** Country pairs by how many cars are wanted along them, most first: the bars beside the map. */
export function directions(loads: readonly Load[], limit = 5): Direction[] {
  const byPair = new Map<string, Direction>();
  for (const load of loads) {
    const key = `${load.fromCountry}-${load.toCountry}`;
    const entry = byPair.get(key) ?? { from: load.fromCountry, to: load.toCountry, cars: 0, onRoute: 0 };
    entry.cars += load.carCount;
    if (isOnMyRoutes(load)) entry.onRoute += load.carCount;
    byPair.set(key, entry);
  }
  return [...byPair.values()]
    .sort((a, b) => b.cars - a.cars || b.onRoute - a.onRoute || a.from.localeCompare(b.from) || a.to.localeCompare(b.to))
    .slice(0, limit);
}

/** Posted within the last day: the "нова" tag on a row. */
export function isNew(load: Load, now: Date = new Date()): boolean {
  const posted = Date.parse(load.createdAt);
  return Number.isFinite(posted) && now.getTime() - posted < 24 * 60 * 60 * 1000;
}

/** Whole calendar days since the load was posted, in the carrier's own time zone (0 = today). */
export function daysSincePosted(load: Load, now: Date = new Date()): number {
  const posted = new Date(load.createdAt);
  if (Number.isNaN(posted.getTime())) return 0;
  const startOf = (d: Date) => new Date(d.getFullYear(), d.getMonth(), d.getDate()).getTime();
  return Math.max(0, Math.round((startOf(now) - startOf(posted)) / 86_400_000));
}
