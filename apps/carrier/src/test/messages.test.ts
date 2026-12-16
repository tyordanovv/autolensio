import { describe, expect, it } from "vitest";
import { bg, en } from "@/lib/messages";

type Shape = string | { fn: number } | Shape[] | { [key: string]: Shape };

/** The structure of a dictionary: keys, array lengths, function arity; not the words. */
function shape(value: unknown): Shape {
  if (typeof value === "string") return "string";
  if (typeof value === "function") return { fn: value.length };
  if (Array.isArray(value)) return value.map(shape);
  if (value && typeof value === "object") {
    return Object.fromEntries(Object.entries(value).map(([k, v]) => [k, shape(v)]));
  }
  return String(typeof value);
}

function strings(value: unknown, path = ""): [string, string][] {
  if (typeof value === "string") return [[path, value]];
  if (value && typeof value === "object") {
    return Object.entries(value).flatMap(([k, v]) => strings(v, path ? `${path}.${k}` : k));
  }
  return [];
}

describe("messages", () => {
  it("English has exactly the Bulgarian keys, arrays and function arities", () => {
    expect(shape(en)).toEqual(shape(bg));
  });

  it("has no empty strings in either language", () => {
    for (const dict of [bg, en]) {
      const empty = strings(dict).filter(([, text]) => text.trim() === "" && text !== " ");
      expect(empty).toEqual([]);
    }
  });

  it("shows loads from dealers as live, under the same name as the loads page", () => {
    expect(bg.common.soon).toBe("Скоро");
    for (const dict of [bg, en]) {
      expect(dict.brand.steps.filter((step) => step.soon)).toEqual([]);
      expect(dict.brand.steps.map((step) => step.title)).toContain(dict.loads.eyebrow);
    }
  });

  it("pluralises loads and cars", () => {
    expect(bg.trips.loadsOnTrip(1)).toBe("1 заявка по курса");
    expect(bg.trips.loadsOnTrip(3)).toBe("3 заявки по курса");
    expect(bg.loads.cars(1)).toBe("1 кола");
    expect(bg.loads.cars(2)).toBe("2 коли");
    expect(en.loads.moreTrips(1)).toBe("and 1 more trip");
  });

  it("pluralises free spots and the publish button", () => {
    expect(bg.trips.freeSpotsCount(1)).toBe("1 свободно място");
    expect(bg.trips.freeSpotsCount(7)).toBe("7 свободни места");
    expect(en.trips.freeSpotsCount(1)).toBe("1 free spot");
    expect(bg.editor.publish(1)).toBe("Публикувай 1 свободно място");
    expect(bg.editor.publish(6)).toBe("Публикувай 6 свободни места");
    expect(bg.editor.publish(0)).toBe("Публикувай курса");
    expect(en.editor.publish(2)).toBe("Publish 2 free spots");
  });
});
