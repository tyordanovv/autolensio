import { isSupportedCountry } from "./countries";
import { isPast, isValidIsoDate, nextWeeklyIso } from "./dates";
import type { Load } from "./loads";
import { parsePrice, priceToInput } from "./price";
import type { Trip, TripInput } from "./trips";

/**
 * The trip editor's state, kept as the text the carrier typed so nothing jumps while typing, and
 * the rules that turn it into a SaveTripRequest. The rules mirror the API's (SaveTripRequest,
 * TripStopRequest, TransportTrip.validate) so a bad trip is caught before it is sent.
 */

export interface StopDraft {
  /** Stable React key: stops are added, removed and reversed. */
  key: string;
  countryCode: string;
  city: string;
}

export interface TripDraft {
  stops: StopDraft[];
  departureDate: string;
  freeSpots: number;
  /** Places on the transporter; the free-spots stepper stops there. */
  capacity: number;
  price: string;
}

export type EditorErrorKey = "errorCountry" | "errorCity" | "errorDate" | "errorDatePast" | "errorPrice";

export interface TripErrors {
  stops: Record<string, { country?: EditorErrorKey; city?: EditorErrorKey }>;
  departureDate?: EditorErrorKey;
  price?: EditorErrorKey;
}

export const MAX_STOPS = 8;
/** The usual two-deck transporter, and the API's TransportTrip.DEFAULT_CAPACITY. */
export const DEFAULT_CAPACITY = 8;
/** The API's TransportTrip.MAX_CAPACITY. */
export const MAX_CAPACITY = 20;
export const CITY_MAX_LENGTH = 100;

let keySeed = 0;
export const newStopKey = () => `stop-${++keySeed}`;

export const stop = (countryCode = "", city = ""): StopDraft => ({ key: newStopKey(), countryCode, city });

/** A new trip: from Bulgaria, where most of these trips start or end, to a country still to pick. */
export function emptyDraft(): TripDraft {
  return { stops: [stop("BG"), stop()], departureDate: "", freeSpots: 1, capacity: DEFAULT_CAPACITY, price: "" };
}

/**
 * A trip for a load that is off the carrier's routes ("Публикувай курс за тази заявка"): pickup
 * city to delivery city, leaving on the first pickup day (or today, if that has passed), with room
 * for the load's cars. The price stays empty: the dealer's offer is not the carrier's price.
 */
export function draftFromLoad(load: Load, today: string, capacity = DEFAULT_CAPACITY): TripDraft {
  return {
    stops: [stop(load.fromCountry, load.fromCity), stop(load.toCountry, load.toCity)],
    departureDate: isPast(load.pickupFrom, today) ? today : load.pickupFrom,
    freeSpots: Math.min(load.carCount, capacity),
    capacity,
    price: "",
  };
}

export type DraftMode = "edit" | "copy" | "return";

export function draftFromTrip(trip: Trip, mode: DraftMode, today: string, locale: string): TripDraft {
  const stops = [...trip.stops].sort((a, b) => a.position - b.position).map((s) => stop(s.countryCode, s.city));
  return {
    stops: mode === "return" ? stops.reverse() : stops,
    // A copy keeps the weekday of a weekly run; a return trip's day depends on the outbound one.
    departureDate: mode === "edit" ? trip.departureDate : mode === "copy" ? nextWeeklyIso(trip.departureDate, today) : "",
    freeSpots: trip.freeSpots,
    capacity: trip.capacity,
    price: priceToInput(trip.pricePerCar, locale),
  };
}

export const isStopComplete = (s: StopDraft) => isSupportedCountry(s.countryCode) && s.city.trim() !== "";

export function validateTrip(draft: TripDraft, today: string): TripErrors {
  const errors: TripErrors = { stops: {} };
  for (const s of draft.stops) {
    const stopErrors: TripErrors["stops"][string] = {};
    if (!isSupportedCountry(s.countryCode)) stopErrors.country = "errorCountry";
    if (s.city.trim() === "") stopErrors.city = "errorCity";
    if (stopErrors.country || stopErrors.city) errors.stops[s.key] = stopErrors;
  }
  if (!isValidIsoDate(draft.departureDate)) errors.departureDate = "errorDate";
  else if (isPast(draft.departureDate, today)) errors.departureDate = "errorDatePast";
  if (!parsePrice(draft.price).ok) errors.price = "errorPrice";
  return errors;
}

export const hasErrors = (errors: TripErrors) =>
  Object.keys(errors.stops).length > 0 || errors.departureDate !== undefined || errors.price !== undefined;

/** Only call after validateTrip found nothing. */
export function toTripInput(draft: TripDraft): TripInput {
  const price = parsePrice(draft.price);
  return {
    stops: draft.stops.map((s) => ({ countryCode: s.countryCode, city: s.city.trim().slice(0, CITY_MAX_LENGTH) })),
    departureDate: draft.departureDate,
    freeSpots: Math.min(draft.freeSpots, draft.capacity),
    capacity: draft.capacity,
    pricePerCar: price.ok ? price.value : null,
  };
}
