import { describe, expect, it } from "vitest";
import { formatDayRange } from "@/lib/dates";
import { carsWaitingByTrip, isOnMyRoutes, loadCountByTrip, loadModels, loadTitle, notDrivableCount, type Load } from "@/lib/loads";
import { bg, en } from "@/lib/messages";

const load = (id: number, matchingTripIds: number[], carCount = 1): Load => ({
  id,
  dealerName: "Auto Ivan",
  dealerCity: "Пловдив",
  fromCountry: "DE",
  fromCity: "Мюнхен",
  toCountry: "BG",
  toCity: "София",
  pickupFrom: "2026-12-17",
  pickupTo: "2026-12-19",
  cars: [{ description: "BMW 320d", year: 2019, count: carCount, drivable: true }],
  carCount,
  pricePerCar: null,
  matchingTripIds,
  createdAt: "2026-12-10T08:00:00Z",
});

describe("formatDayRange", () => {
  it("writes a pickup window the short way", () => {
    expect(formatDayRange("2026-12-18", "2026-12-18", "bg-BG")).toBe("18 дек");
    expect(formatDayRange("2026-12-17", "2026-12-19", "bg-BG")).toBe("17–19 дек");
    expect(formatDayRange("2026-12-30", "2027-01-02", "bg-BG")).toBe("30 дек – 2 яну");
    expect(formatDayRange("2026-12-17", "2026-12-19", "en-GB")).toBe("17–19 Dec");
  });

  it("names both months when the same month falls in different years", () => {
    expect(formatDayRange("2026-12-30", "2027-12-02", "bg-BG")).toBe("30 дек – 2 дек");
  });
});

describe("loadCountByTrip", () => {
  it("counts each load once for every trip it fits", () => {
    const counts = loadCountByTrip([load(1, [10, 11]), load(2, [10])]);
    expect(counts.get(10)).toBe(2);
    expect(counts.get(11)).toBe(1);
    expect(counts.get(12)).toBeUndefined();
  });

  it("is empty before the loads arrive", () => {
    expect(loadCountByTrip(undefined).size).toBe(0);
  });
});

describe("carsWaitingByTrip", () => {
  it("adds up the cars, not the loads, along each trip", () => {
    const cars = carsWaitingByTrip([load(1, [10, 11], 3), load(2, [10], 2), load(3, [])]);
    expect(cars.get(10)).toBe(5);
    expect(cars.get(11)).toBe(3);
    expect(cars.size).toBe(2);
  });

  it("calls a load on the carrier's routes when any trip fits it", () => {
    expect(isOnMyRoutes(load(1, [10]))).toBe(true);
    expect(isOnMyRoutes(load(2, []))).toBe(false);
  });
});

describe("a load's cars in words", () => {
  it("names the one car with its year, or every model", () => {
    const one = load(1, []);
    expect(loadTitle(one)).toBe("BMW 320d 2019");
    expect(loadModels(one)).toBe("BMW 320d");
    const several: Load = {
      ...one,
      cars: [
        { description: "VW Golf 8", year: 2021, count: 3, drivable: true },
        { description: "BMW X5", year: null, count: 2, drivable: true },
      ],
      carCount: 5,
    };
    expect(loadTitle(several)).toBe("VW Golf 8, BMW X5");
  });
});

describe("cars that don't run", () => {
  const withCars = (cars: Load["cars"]): Load => ({ ...load(1, []), cars, carCount: cars.reduce((sum, car) => sum + car.count, 0) });

  it("counts the cars the dealer said aren't drivable, and nothing the dealer wasn't asked", () => {
    expect(notDrivableCount(load(1, []))).toBe(0);
    expect(notDrivableCount(withCars([
      { description: "VW Golf 8", year: 2021, count: 3, drivable: true },
      { description: "BMW X5", year: null, count: 2, drivable: false },
    ]))).toBe(2);
    expect(notDrivableCount(withCars([{ description: "BMW 320d", year: 2019, count: 1, drivable: null }]))).toBe(0);
  });

  it("says whether all of them or how many", () => {
    const { notDrivable } = bg.loads;
    expect(notDrivable(1, 1)).toBe("Не е в движение");
    expect(notDrivable(3, 3)).toBe("Не са в движение");
    expect(notDrivable(1, 4)).toBe("1 не е в движение");
    expect(notDrivable(2, 5)).toBe("2 не са в движение");
    expect(en.loads.notDrivable(2, 5)).toBe("2 not drivable");
  });
});
