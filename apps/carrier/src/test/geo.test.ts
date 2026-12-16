import { describe, expect, it } from "vitest";
import { bayLayout } from "@/lib/bays";
import { arcPath, cityKey, fitView, LAND_DOTS, LAND_ROWS, locate, MAP_H, MAP_W, project } from "@/lib/geo";

describe("project", () => {
  // Where the carrier demo's map puts these cities, read off its markup.
  it.each([
    ["Sofia", 42.6977, 23.3219, 420.8, 291.7],
    ["Rotterdam", 51.9244, 4.4777, 149.8, 85.8],
  ])("puts %s where the demo's map does", (_, lat, lon, x, y) => {
    const p = project(lat, lon);
    expect(p.x).toBeCloseTo(x, 0);
    expect(p.y).toBeCloseTo(y, 0);
  });
});

describe("the land", () => {
  it("has the demo's grid of dots", () => {
    expect(LAND_ROWS).toHaveLength(61);
    expect(LAND_ROWS.every((row) => row.length === 75)).toBe(true);
    expect(LAND_DOTS).toHaveLength(2926);
    expect(LAND_DOTS.every((d) => d.x >= 0 && d.x <= MAP_W && d.y >= 0 && d.y <= MAP_H)).toBe(true);
  });
});

describe("locate", () => {
  it("finds a city by any of its names, however it is typed", () => {
    const munich = locate("DE", "Мюнхен");
    expect(munich.exact).toBe(true);
    expect(locate("de", "München")).toEqual(munich);
    expect(locate("DE", "munchen")).toEqual(munich);
    expect(locate("BG", "veliko-tarnovo")).toEqual(locate("BG", "Велико  Търново"));
    expect(locate("BG", "гр. София")).toEqual(locate("BG", "Sofia"));
  });

  it("puts an unknown city near its country's middle, the same place every time", () => {
    const a = locate("DE", "Kleinstadt");
    expect(a.exact).toBe(false);
    expect(locate("DE", "Kleinstadt")).toEqual(a);
    expect(locate("DE", "Anderdorf")).not.toEqual(a);
  });

  it("folds names into one key", () => {
    expect(cityKey("  Straße  ")).toBe("strasse");
    expect(cityKey("град Русе")).toBe("русе");
  });
});

describe("arcs and the view", () => {
  it("draws one curve per leg", () => {
    expect(arcPath([])).toBe("");
    expect(arcPath([project(42.7, 23.3), project(48.1, 11.6), project(51.9, 4.5)]).match(/Q/g)).toHaveLength(2);
  });

  it("frames every point at the asked ratio, inside the map", () => {
    const points = [locate("BG", "София"), locate("NL", "Rotterdam")];
    const view = fitView(points, 1.2);
    expect(view.w / view.h).toBeCloseTo(1.2, 5);
    for (const p of points) {
      expect(p.x).toBeGreaterThanOrEqual(view.x);
      expect(p.x).toBeLessThanOrEqual(view.x + view.w);
      expect(p.y).toBeGreaterThanOrEqual(view.y);
      expect(p.y).toBeLessThanOrEqual(view.y + view.h);
    }
    expect(view.x).toBeGreaterThanOrEqual(0);
    expect(view.y + view.h).toBeLessThanOrEqual(MAP_H);
  });

  it("does not zoom in past a minimum width on one city", () => {
    expect(fitView([locate("BG", "София")], 1.2).w).toBeGreaterThanOrEqual(230);
  });
});

describe("bayLayout", () => {
  it("splits the places between the decks, an odd one below", () => {
    expect(bayLayout(8)).toEqual({ top: 4, bottom: 4, perDeck: 4 });
    expect(bayLayout(7)).toEqual({ top: 3, bottom: 4, perDeck: 4 });
    expect(bayLayout(1)).toEqual({ top: 0, bottom: 1, perDeck: 1 });
    expect(bayLayout(0)).toEqual({ top: 0, bottom: 1, perDeck: 1 });
  });
});
