import { skipToken, useMutation, useQuery, useQueryClient, type QueryClient } from "@tanstack/react-query";
import { api } from "./api";

/** One line of a load: a model as the dealer wrote it, its year (null when left out), how many of it. */
export interface LoadCar {
  description: string;
  year: number | null;
  count: number;
  /**
   * Whether these cars can be driven onto the transporter; false means they have to be winched.
   * Dealers must answer it; null only on lines posted before they were asked.
   */
  drivable: boolean | null;
}

/**
 * LoadResponse from /api/carrier/loads?scope=all: the cars a dealer wants moved. `matchingTripIds`
 * names this carrier's upcoming, active trips with free spots that it fits (pickup country before
 * delivery country on the route, departure from three days before the pickup window to its last
 * day); empty for a load off the carrier's routes.
 */
export interface Load {
  id: number;
  dealerName: string | null;
  dealerCity: string | null;
  fromCountry: string;
  fromCity: string;
  toCountry: string;
  toCity: string;
  /** yyyy-MM-dd: the pickup window. */
  pickupFrom: string;
  pickupTo: string;
  /** The car lines in the dealer's order: one model each, up to 20 cars in all. */
  cars: LoadCar[];
  /** Every line's count added up. */
  carCount: number;
  /** Euro per car; null means the dealer stated no price. */
  pricePerCar: number | null;
  /** The carrier's trips it fits, soonest first; empty when it is off their routes. */
  matchingTripIds: number[];
  /** When the dealer posted it (UTC, "2026-12-15T09:30:00Z"). */
  createdAt: string;
}

/** LoadContactResponse: what "Покажи контакта" reveals. */
export interface LoadContact {
  dealerName: string | null;
  contactName: string | null;
  phone: string | null;
  email: string;
}

export const loadsKey = ["loads"] as const;

/**
 * Every open load, each marked with the trips it fits: one request serves both tabs of Заявки and
 * the counts. Only for a signed-in carrier: a dealer session must never call /carrier/** (see AppShell).
 */
export function useLoads() {
  return useQuery({
    queryKey: loadsKey,
    queryFn: ({ signal }) => api<Load[]>("/carrier/loads?scope=all", { signal }),
  });
}

/** "BMW 320d Touring 2019": one car line as a phrase. */
export const carText = (car: LoadCar): string => (car.year ? `${car.description} ${car.year}` : car.description);

/** What a load carries, in a line: its model, or every model, comma separated ("VW Golf 8, BMW X5"). */
export const loadModels = (load: Pick<Load, "cars">): string => load.cars.map((car) => car.description).join(", ");

/** How many of a load's cars don't run and have to be winched on: 0 when none, or when the dealer wasn't asked. */
export const notDrivableCount = (load: Pick<Load, "cars">): number =>
  load.cars.reduce((sum, car) => sum + (car.drivable === false ? car.count : 0), 0);

/** The load panel's title: the one car with its year, or every model. */
export const loadTitle = (load: Pick<Load, "cars">): string =>
  load.cars.length === 1 ? carText(load.cars[0]) : loadModels(load);

/** The load fits one of the carrier's own trips: what the board leads with and counts. */
export const isOnMyRoutes = (load: Load) => load.matchingTripIds.length > 0;

/** Which loads fit follows the trips: refresh after any change to a trip or its free spots. */
export function refreshLoads(queryClient: QueryClient) {
  void queryClient.invalidateQueries({ queryKey: loadsKey });
}

const contactKey = (id: number) => ["loadContact", id] as const;

/**
 * A contact already revealed in this session, so it stays open when the carrier comes back to the
 * page. Never fetched by itself: each reveal is a POST the dealer's count depends on.
 */
export function useLoadContact(id: number) {
  return useQuery<LoadContact>({ queryKey: contactKey(id), queryFn: skipToken, gcTime: 30 * 60_000 });
}

export function useRevealLoadContact() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => api<LoadContact>(`/carrier/loads/${id}/contact`, { method: "POST" }),
    onSuccess: (contact, id) => queryClient.setQueryData(contactKey(id), contact),
    // A 404 means the dealer closed or deleted the load meanwhile: drop it from the list.
    onError: () => refreshLoads(queryClient),
  });
}

/** How many loads fit each trip. */
export function loadCountByTrip(loads: readonly Load[] | undefined): Map<number, number> {
  const counts = new Map<number, number>();
  for (const load of loads ?? []) {
    for (const tripId of load.matchingTripIds) counts.set(tripId, (counts.get(tripId) ?? 0) + 1);
  }
  return counts;
}

/** How many cars wait along each trip ("5 коли чакат по маршрута" on a trip card). */
export function carsWaitingByTrip(loads: readonly Load[] | undefined): Map<number, number> {
  const cars = new Map<number, number>();
  for (const load of loads ?? []) {
    for (const tripId of load.matchingTripIds) cars.set(tripId, (cars.get(tripId) ?? 0) + load.carCount);
  }
  return cars;
}
