import { describe, expect, it } from "vitest";
import {
  applyFilters,
  daysSincePosted,
  DEFAULT_FILTERS,
  directions,
  hasNarrowing,
  isNew,
  readFilters,
  writeFilters,
  type LoadFilters,
} from "@/lib/loadFilters";
import type { Load } from "@/lib/loads";

const load = (id: number, overrides: Partial<Load> = {}): Load => ({
  id,
  dealerName: "Auto Ivan",
  dealerCity: "Пловдив",
  fromCountry: "DE",
  fromCity: "München",
  toCountry: "BG",
  toCity: "София",
  pickupFrom: "2026-12-17",
  pickupTo: "2026-12-19",
  cars: [{ description: "BMW 320d", year: 2019, count: 1, drivable: true }],
  carCount: 1,
  pricePerCar: null,
  matchingTripIds: [],
  createdAt: "2026-12-10T08:00:00Z",
  ...overrides,
});

const filters = (overrides: Partial<LoadFilters> = {}): LoadFilters => ({ ...DEFAULT_FILTERS, ...overrides });
const ids = (loads: Load[]) => loads.map((l) => l.id);

const board = [
  load(1, { matchingTripIds: [10], pricePerCar: 450, createdAt: "2026-12-09T08:00:00Z", pickupFrom: "2026-12-20" }),
  load(2, { fromCountry: "IT", fromCity: "Milano", cars: [{ description: "Škoda Octavia", year: 2019, count: 1, drivable: true }], pricePerCar: 700, createdAt: "2026-12-10T09:00:00Z" }),
  load(3, { matchingTripIds: [10, 11], toCountry: "RO", toCity: "Букурещ", createdAt: "2026-12-08T08:00:00Z", pickupFrom: "2026-12-15", pickupTo: "2026-12-15" }),
  load(4, { fromCountry: "NL", fromCity: "Rotterdam", dealerName: "Car Point", cars: [{ description: "BMW 320d", year: 2021, count: 1, drivable: true }], createdAt: "2026-12-10T10:00:00Z" }),
];

describe("applyFilters", () => {
  it("lists only the loads on the carrier's trips by default, newest first", () => {
    expect(ids(applyFilters(board, filters()))).toEqual([1, 3]);
    expect(ids(applyFilters(board, filters({ scope: "all" })))).toEqual([4, 2, 1, 3]);
  });

  it("narrows to one trip whatever the tab says", () => {
    expect(ids(applyFilters(board, filters({ trip: 11 })))).toEqual([3]);
    expect(ids(applyFilters(board, filters({ scope: "all", trip: 11 })))).toEqual([3]);
  });

  it("filters by the country a load leaves from and goes to, and by a stated price", () => {
    expect(ids(applyFilters(board, filters({ scope: "all", from: "IT" })))).toEqual([2]);
    expect(ids(applyFilters(board, filters({ scope: "all", to: "RO" })))).toEqual([3]);
    expect(ids(applyFilters(board, filters({ scope: "all", priced: true })))).toEqual([2, 1]);
  });

  it("searches cities, cars, dealers, years and country names, without caring for accents", () => {
    const all = (q: string, names?: (code: string) => string[]) => ids(applyFilters(board, filters({ scope: "all", q }), names));
    expect(all("munchen")).toEqual([1, 3]);
    // The gazetteer's other names: "Мюнхен" and "Munich" find "München", "sofia" finds "София".
    expect(all("мюнхен")).toEqual([1, 3]);
    expect(all("munich")).toEqual([1, 3]);
    expect(all("sofia")).toEqual([4, 2, 1]);
    expect(all("skoda")).toEqual([2]);
    expect(all("car point")).toEqual([4]);
    expect(all("2021")).toEqual([4]);
    expect(all("букурещ")).toEqual([3]);
    expect(all("италия", (code) => (code === "IT" ? ["Италия", "Italy"] : []))).toEqual([2]);
    expect(all("milano bmw")).toEqual([]);
  });

  it("finds a load by any of its models and years", () => {
    const mixed = load(5, {
      cars: [
        { description: "VW Golf 8", year: 2021, count: 3, drivable: true },
        { description: "BMW X5 xDrive30d", year: null, count: 2, drivable: true },
      ],
      carCount: 5,
    });
    const find = (q: string) => ids(applyFilters([mixed, board[1]], filters({ scope: "all", q })));
    expect(find("golf")).toEqual([5]);
    expect(find("x5")).toEqual([5]);
    expect(find("2021")).toEqual([5]);
  });

  it("puts the best price first and loads without a price last", () => {
    expect(ids(applyFilters(board, filters({ scope: "all", sort: "price" })))).toEqual([2, 1, 3, 4]);
  });

  it("orders by the soonest pickup", () => {
    expect(ids(applyFilters(board, filters({ scope: "all", sort: "pickup" })))).toEqual([3, 2, 4, 1]);
  });
});

describe("readFilters and writeFilters", () => {
  it("keeps a plain address plain and reads it back as the defaults", () => {
    expect(writeFilters(DEFAULT_FILTERS).toString()).toBe("");
    expect(readFilters(new URLSearchParams())).toEqual(DEFAULT_FILTERS);
  });

  it("round-trips every filter and keeps the open load", () => {
    const f = filters({ scope: "all", q: "bmw", sort: "price", trip: 12, from: "DE", to: "BG", priced: true });
    const params = writeFilters(f, new URLSearchParams("load=5&trip=3"));
    expect(params.get("load")).toBe("5");
    expect(readFilters(params)).toEqual(f);
  });

  it("ignores what it doesn't understand", () => {
    expect(readFilters(new URLSearchParams("scope=x&sort=cheap&trip=-2&from=Germany&to=bg&priced=yes"))).toEqual({
      ...DEFAULT_FILTERS,
      to: "BG",
    });
  });

  it("offers to clear only filters beyond the tab and the order", () => {
    expect(hasNarrowing(filters({ scope: "all", sort: "price" }))).toBe(false);
    expect(hasNarrowing(filters({ q: "  " }))).toBe(false);
    expect(hasNarrowing(filters({ priced: true }))).toBe(true);
    expect(hasNarrowing(filters({ trip: 4 }))).toBe(true);
  });
});

describe("directions", () => {
  it("adds up cars per country pair, the part on the carrier's trips apart", () => {
    const rows = directions([
      load(1, { carCount: 3, matchingTripIds: [10] }),
      load(2, { carCount: 2 }),
      load(3, { fromCountry: "IT", carCount: 4 }),
      load(4, { fromCountry: "NL", carCount: 1, matchingTripIds: [10] }),
    ]);
    expect(rows).toEqual([
      { from: "DE", to: "BG", cars: 5, onRoute: 3 },
      { from: "IT", to: "BG", cars: 4, onRoute: 0 },
      { from: "NL", to: "BG", cars: 1, onRoute: 1 },
    ]);
  });

  it("keeps only the busiest few", () => {
    const many = ["AT", "BE", "CZ", "DE", "ES", "FR", "IT"].map((cc, i) => load(i, { fromCountry: cc }));
    expect(directions(many, 5)).toHaveLength(5);
  });
});

describe("age of a load", () => {
  const now = new Date(2026, 11, 10, 18, 0);

  it("calls a load new for its first day", () => {
    expect(isNew(load(1, { createdAt: new Date(2026, 11, 10, 1, 0).toISOString() }), now)).toBe(true);
    expect(isNew(load(1, { createdAt: new Date(2026, 11, 9, 17, 0).toISOString() }), now)).toBe(false);
    expect(isNew(load(1, { createdAt: "" }), now)).toBe(false);
  });

  it("counts calendar days since it was posted", () => {
    expect(daysSincePosted(load(1, { createdAt: new Date(2026, 11, 10, 0, 5).toISOString() }), now)).toBe(0);
    expect(daysSincePosted(load(1, { createdAt: new Date(2026, 11, 9, 23, 55).toISOString() }), now)).toBe(1);
    expect(daysSincePosted(load(1, { createdAt: new Date(2026, 11, 3, 12, 0).toISOString() }), now)).toBe(7);
  });
});
