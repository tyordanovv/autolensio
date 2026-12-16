/** Shared by the rail drawings (components/RouteRail, components/RouteEditor) and the lists. */

export type NodeRole = "origin" | "transit" | "destination";

export const nodeRole = (index: number, count: number): NodeRole =>
  index === 0 ? "origin" : index === count - 1 ? "destination" : "transit";

export interface RailStop {
  countryCode: string;
  city: string;
}

/** "София → Мюнхен → Лион": the route as one line of text, for labels and the past-trip list. */
export function routeText(stops: readonly RailStop[]): string {
  return stops.map((s) => s.city).join(" → ");
}

/** A trip's stops in route order (the API sends positions; the order on the wire is not promised). */
export function sortedStops<S extends RailStop & { position: number }>(trip: { stops: readonly S[] }): S[] {
  return [...trip.stops].sort((a, b) => a.position - b.position);
}

/** "Ротердам → София": the two ends only, the title of a card; the route line shows the stops between. */
export function tripTitle(trip: { stops: readonly (RailStop & { position: number })[] }): string {
  const stops = sortedStops(trip);
  return routeText([stops[0], stops[stops.length - 1]]);
}
