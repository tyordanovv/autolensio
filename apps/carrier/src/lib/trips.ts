import { useMutation, useQuery, useQueryClient, type QueryClient } from "@tanstack/react-query";
import { api, SessionExpiredError } from "./api";
import { refreshLoads } from "./loads";

/** TripResponse from /api/carrier/trips. */
export interface TripStop {
  position: number;
  countryCode: string;
  city: string;
}

export interface Trip {
  id: number;
  carrierCompanyName: string | null;
  carrierCity: string | null;
  carrierVerified: boolean;
  stops: TripStop[];
  /** yyyy-MM-dd */
  departureDate: string;
  freeSpots: number;
  /** Cars the transporter carries in all; freeSpots never exceeds it. */
  capacity: number;
  /** False while paused: no loads match it (the "Активен" switch on the card). */
  active: boolean;
  /** Euro; null means "по договаряне". */
  pricePerCar: number | null;
  contactRevealCount: number;
  createdAt: string;
  updatedAt: string;
}

/** SaveTripRequest. Positions are assigned by the API from the order. */
export interface TripInput {
  stops: { countryCode: string; city: string }[];
  departureDate: string;
  freeSpots: number;
  capacity: number;
  pricePerCar: number | null;
}

export const tripsKey = ["trips"] as const;

export function useTrips() {
  return useQuery({
    queryKey: tripsKey,
    queryFn: ({ signal }) => api<Trip[]>("/carrier/trips", { signal }),
  });
}

function sortTrips(trips: Trip[]): Trip[] {
  return [...trips].sort((a, b) => a.departureDate.localeCompare(b.departureDate) || a.id - b.id);
}

function putTrip(queryClient: QueryClient, trip: Trip) {
  queryClient.setQueryData<Trip[]>(tripsKey, (trips) =>
    trips ? sortTrips([...trips.filter((t) => t.id !== trip.id), trip]) : trips,
  );
}

function patchTrip(queryClient: QueryClient, id: number, patch: Partial<Trip>) {
  queryClient.setQueryData<Trip[]>(tripsKey, (trips) => trips?.map((t) => (t.id === id ? { ...t, ...patch } : t)));
}

export function useSaveTrip() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, input }: { id?: number; input: TripInput }) =>
      id === undefined
        ? api<Trip>("/carrier/trips", { method: "POST", body: input })
        : api<Trip>(`/carrier/trips/${id}`, { method: "PUT", body: input }),
    onSuccess: (trip) => {
      putTrip(queryClient, trip);
      // The rest of the list may have moved meanwhile (another tab, a reveal count): refresh it quietly.
      void queryClient.invalidateQueries({ queryKey: tripsKey });
      refreshLoads(queryClient);
    },
  });
}

export function useDeleteTrip() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => api<void>(`/carrier/trips/${id}`, { method: "DELETE" }),
    onSuccess: (_, id) => {
      queryClient.setQueryData<Trip[]>(tripsKey, (trips) => trips?.filter((t) => t.id !== id));
      void queryClient.invalidateQueries({ queryKey: tripsKey });
      refreshLoads(queryClient);
    },
  });
}

/**
 * The card's "Активен" switch: flips at once, then PATCHes. A failure puts the switch back and the
 * caller toasts. Pausing or resuming changes which loads fit, so the loads list is refreshed.
 */
export function useSetTripActive() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, active }: { id: number; active: boolean }) =>
      api<Trip>(`/carrier/trips/${id}/active`, { method: "PATCH", body: { active } }),
    onMutate: ({ id, active }) => {
      void queryClient.cancelQueries({ queryKey: tripsKey });
      patchTrip(queryClient, id, { active });
    },
    onSuccess: (trip) => {
      putTrip(queryClient, trip);
      refreshLoads(queryClient);
    },
    onError: (_error, { id, active }) => patchTrip(queryClient, id, { active: !active }),
  });
}

/*
 * Free spots: the one action a carrier repeats all day, so it must feel instant. Each tap updates
 * the cached trip at once; the PATCH goes out after a short pause, so five quick taps are one
 * request, and requests for one trip never overlap. If the last one fails, the number goes back
 * to what the server holds and the caller shows a toast. This lives outside React on purpose:
 * leaving the screen mid-pause must not drop the change.
 */

export const SPOTS_DEBOUNCE_MS = 450;

interface SpotSync {
  /** The value waiting to be sent, if any. */
  target?: number;
  timer?: ReturnType<typeof setTimeout>;
  /** What the server last confirmed. */
  confirmed: number;
  /** Requests for this trip run one after another. */
  chain: Promise<void>;
}

const spotSyncs = new Map<number, SpotSync>();

export function setFreeSpots(queryClient: QueryClient, trip: Trip, next: number, onError: () => void) {
  let sync = spotSyncs.get(trip.id);
  if (!sync) {
    sync = { confirmed: trip.freeSpots, chain: Promise.resolve() };
    spotSyncs.set(trip.id, sync);
  }
  sync.target = next;
  // A refetch landing now would put the old number back for a moment.
  void queryClient.cancelQueries({ queryKey: tripsKey });
  patchTrip(queryClient, trip.id, { freeSpots: next });

  clearTimeout(sync.timer);
  const current = sync;
  current.timer = setTimeout(() => {
    current.timer = undefined;
    current.chain = current.chain.then(() => send(queryClient, trip.id, current, onError));
  }, SPOTS_DEBOUNCE_MS);
}

async function send(queryClient: QueryClient, id: number, sync: SpotSync, onError: () => void) {
  const target = sync.target;
  if (target === undefined) return;
  sync.target = undefined;
  const idle = () => sync.target === undefined && sync.timer === undefined;

  try {
    const saved = await api<Trip>(`/carrier/trips/${id}/free-spots`, { method: "PATCH", body: { freeSpots: target } });
    sync.confirmed = saved.freeSpots;
    if (idle()) {
      putTrip(queryClient, saved);
      // A full trip drops out of the loads list, and one with room again comes back.
      refreshLoads(queryClient);
    }
  } catch (error) {
    if (idle()) patchTrip(queryClient, id, { freeSpots: sync.confirmed });
    if (!(error instanceof SessionExpiredError)) onError();
  } finally {
    if (idle() && spotSyncs.get(id) === sync) spotSyncs.delete(id);
  }
}

/** Cities this carrier has used before, per country, most recent trip first: typing suggestions. */
export function usedCities(trips: readonly Trip[] | undefined): Map<string, string[]> {
  const byCountry = new Map<string, string[]>();
  for (const trip of [...(trips ?? [])].sort((a, b) => b.departureDate.localeCompare(a.departureDate))) {
    for (const stop of trip.stops) {
      const list = byCountry.get(stop.countryCode) ?? [];
      if (!list.includes(stop.city)) list.push(stop.city);
      byCountry.set(stop.countryCode, list);
    }
  }
  return byCountry;
}
