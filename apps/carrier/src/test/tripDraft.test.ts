import { describe, expect, it } from "vitest";
import { addDaysIso, daysBetween, formatTripDate, nextWeeklyIso, relativeDay } from "@/lib/dates";
import { formatPrice, parsePrice, priceToInput } from "@/lib/price";
import {
  draftFromLoad,
  draftFromTrip,
  emptyDraft,
  hasErrors,
  stop,
  toTripInput,
  validateTrip,
  type TripDraft,
} from "@/lib/tripDraft";
import type { Load } from "@/lib/loads";
import type { Trip } from "@/lib/trips";
import { bg } from "@/lib/messages";

const TODAY = "2026-12-10"; // a Thursday

const trip = (overrides: Partial<Trip> = {}): Trip => ({
  id: 7,
  carrierCompanyName: "Транс Ауто",
  carrierCity: "Пловдив",
  carrierVerified: false,
  stops: [
    { position: 2, countryCode: "FR", city: "Лион" },
    { position: 0, countryCode: "BG", city: "Пловдив" },
    { position: 1, countryCode: "DE", city: "Мюнхен" },
  ],
  departureDate: "2026-12-04",
  freeSpots: 3,
  capacity: 9,
  active: true,
  pricePerCar: 450.5,
  contactRevealCount: 0,
  createdAt: "2026-11-30T10:00:00Z",
  updatedAt: "2026-11-30T10:00:00Z",
  ...overrides,
});

describe("parsePrice", () => {
  it.each([
    ["", null],
    ["  ", null],
    ["450", 450],
    ["450,50", 450.5],
    ["450.5", 450.5],
    ["1 200", 1200],
    ["1\u00a0200,00", 1200],
    ["€ 450", 450],
    ["450 евро", 450],
    ["0", 0],
  ])("reads %j as %j", (text, value) => {
    expect(parsePrice(text)).toEqual({ ok: true, value });
  });

  it.each(["1.200", "45,555", "-5", "abc", "1234567", "4 5 0x"])("rejects %j", (text) => {
    expect(parsePrice(text).ok).toBe(false);
  });

  it("writes stored prices back the way they are typed", () => {
    expect(priceToInput(450, "bg-BG")).toBe("450");
    expect(priceToInput(450.5, "bg-BG")).toBe("450,50");
    expect(priceToInput(450.5, "en-GB")).toBe("450.50");
    expect(priceToInput(null, "bg-BG")).toBe("");
  });

  it("formats euro with cents only when there are any", () => {
    expect(formatPrice(450, "bg-BG")).toBe("450\u00a0€");
    expect(formatPrice(450.5, "en-GB")).toBe("€450.50");
  });
});

describe("validateTrip", () => {
  const valid = (): TripDraft => ({
    stops: [stop("BG", "София"), stop("DE", "Мюнхен")],
    departureDate: "2026-12-12",
    freeSpots: 2,
    capacity: 8,
    price: "",
  });

  it("accepts a complete trip and builds the request", () => {
    const draft = valid();
    expect(hasErrors(validateTrip(draft, TODAY))).toBe(false);
    expect(toTripInput({ ...draft, stops: [stop("BG", "  София "), stop("DE", "Мюнхен")], price: "450,50" })).toEqual({
      stops: [
        { countryCode: "BG", city: "София" },
        { countryCode: "DE", city: "Мюнхен" },
      ],
      departureDate: "2026-12-12",
      freeSpots: 2,
      capacity: 8,
      pricePerCar: 450.5,
    });
  });

  it("never sends more free spots than the transporter has places", () => {
    expect(toTripInput({ ...valid(), freeSpots: 9, capacity: 6 })).toMatchObject({ freeSpots: 6, capacity: 6 });
  });

  it("flags each missing country and city by stop", () => {
    const draft = valid();
    draft.stops = [stop("BG", ""), stop("", "Мюнхен"), stop("XX", " ")];
    const errors = validateTrip(draft, TODAY);
    const [a, b, c] = draft.stops.map((s) => errors.stops[s.key]);
    expect(a).toEqual({ city: "errorCity" });
    expect(b).toEqual({ country: "errorCountry" });
    expect(c).toEqual({ country: "errorCountry", city: "errorCity" });
  });

  it("requires a date that has not passed, and a readable price", () => {
    expect(validateTrip({ ...valid(), departureDate: "" }, TODAY).departureDate).toBe("errorDate");
    expect(validateTrip({ ...valid(), departureDate: "2026-12-09" }, TODAY).departureDate).toBe("errorDatePast");
    expect(validateTrip({ ...valid(), departureDate: TODAY }, TODAY).departureDate).toBeUndefined();
    expect(validateTrip({ ...valid(), price: "1.200" }, TODAY).price).toBe("errorPrice");
  });

  it("starts a new trip from Bulgaria with the destination still to choose", () => {
    const draft = emptyDraft();
    expect(draft.stops.map((s) => s.countryCode)).toEqual(["BG", ""]);
    expect(hasErrors(validateTrip(draft, TODAY))).toBe(true);
  });
});

describe("draftFromTrip", () => {
  it("edits the trip as it is, stops in route order", () => {
    const draft = draftFromTrip(trip({ departureDate: "2026-12-12" }), "edit", TODAY, "bg-BG");
    expect(draft.stops.map((s) => s.city)).toEqual(["Пловдив", "Мюнхен", "Лион"]);
    expect(draft.departureDate).toBe("2026-12-12");
    expect(draft.price).toBe("450,50");
    expect(draft.freeSpots).toBe(3);
    expect(draft.capacity).toBe(9);
  });

  it("copies to the same weekday, on or after today", () => {
    expect(draftFromTrip(trip(), "copy", TODAY, "bg-BG").departureDate).toBe("2026-12-11");
    // An upcoming trip's copy goes a week further, never onto the same day.
    expect(draftFromTrip(trip({ departureDate: "2026-12-12" }), "copy", TODAY, "bg-BG").departureDate).toBe(
      "2026-12-19",
    );
  });

  it("turns the route around for the way back and leaves the day open", () => {
    const draft = draftFromTrip(trip(), "return", TODAY, "bg-BG");
    expect(draft.stops.map((s) => s.city)).toEqual(["Лион", "Мюнхен", "Пловдив"]);
    expect(draft.departureDate).toBe("");
  });

  it("gives every stop its own key", () => {
    const keys = draftFromTrip(trip(), "copy", TODAY, "bg-BG").stops.map((s) => s.key);
    expect(new Set(keys).size).toBe(keys.length);
  });
});

describe("draftFromLoad", () => {
  const load = (overrides: Partial<Load> = {}): Load => ({
    id: 3,
    dealerName: "Auto Ivan",
    dealerCity: "Пловдив",
    fromCountry: "DE",
    fromCity: "Мюнхен",
    toCountry: "BG",
    toCity: "Пловдив",
    pickupFrom: "2026-12-14",
    pickupTo: "2026-12-16",
    cars: [{ description: "BMW 320d", year: 2019, count: 3, drivable: true }],
    carCount: 3,
    pricePerCar: 600,
    matchingTripIds: [],
    createdAt: "2026-12-09T08:00:00Z",
    ...overrides,
  });

  it("plans the load's way on its first pickup day, with room for its cars and no price", () => {
    const draft = draftFromLoad(load(), TODAY);
    expect(draft.stops.map((s) => [s.countryCode, s.city])).toEqual([
      ["DE", "Мюнхен"],
      ["BG", "Пловдив"],
    ]);
    expect(draft.departureDate).toBe("2026-12-14");
    expect(draft.freeSpots).toBe(3);
    expect(draft.capacity).toBe(8);
    expect(draft.price).toBe("");
    expect(hasErrors(validateTrip(draft, TODAY))).toBe(false);
  });

  it("leaves today when the pickup window has started, and caps the spots at the capacity", () => {
    const draft = draftFromLoad(load({ pickupFrom: "2026-12-08", carCount: 12 }), TODAY, 10);
    expect(draft.departureDate).toBe(TODAY);
    expect(draft.freeSpots).toBe(10);
    expect(draft.capacity).toBe(10);
  });
});

describe("dates", () => {
  it("counts calendar days across the daylight-saving change", () => {
    expect(addDaysIso("2026-03-28", 1)).toBe("2026-03-29");
    expect(addDaysIso("2026-03-29", 1)).toBe("2026-03-30");
    expect(daysBetween("2026-10-24", "2026-10-26")).toBe(2);
  });

  it("finds the next run of a weekly trip", () => {
    expect(nextWeeklyIso("2026-11-26", TODAY)).toBe("2026-12-10");
    expect(nextWeeklyIso("2026-11-27", TODAY)).toBe("2026-12-11");
  });

  it("says today, tomorrow and in N days for the next two weeks only", () => {
    expect(relativeDay(TODAY, TODAY, bg.trips)).toBe("днес");
    expect(relativeDay("2026-12-11", TODAY, bg.trips)).toBe("утре");
    expect(relativeDay("2026-12-15", TODAY, bg.trips)).toBe("след 5 дни");
    expect(relativeDay("2026-12-30", TODAY, bg.trips)).toBeNull();
    expect(relativeDay("2026-12-09", TODAY, bg.trips)).toBeNull();
  });

  it("writes the card heading in full", () => {
    expect(formatTripDate("2026-12-12", "bg-BG")).toBe("Събота, 12 декември");
    expect(formatTripDate("2026-12-12", "en-GB")).toBe("Saturday 12 December");
  });
});
