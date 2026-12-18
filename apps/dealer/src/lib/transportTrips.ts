/**
 * Carriers' trips ("курсове"), as a dealer finds them: every trip still on the board, or those on
 * a route, or those that fit one of the dealer's own loads. A carrier posts a trip in the carrier
 * app (tovar.autolensio.com) with its stops in order, a departure date, the free spots on the
 * transporter and an optional price per car; the dealer reveals the carrier's contact and they
 * agree the rest by phone. Nothing is booked here.
 * The search state lives in the address, so it survives a reload and can be shared.
 */
import { isValidIsoDate } from './transportDates';
import { TRANSPORT_COUNTRIES } from './transportLoads';

/** One stop of a trip; `position` 0 is where it starts, the highest where it ends. */
export interface TripStop {
  position: number;
  countryCode: string;
  city: string;
}

/** TripResponse from /api/transport/trips and /api/transport/loads/:id/trips. */
export interface CarrierTrip {
  id: number;
  /** The carrier's company; null only if the account is gone. */
  carrierCompanyName: string | null;
  carrierCity: string | null;
  /** Checked by the Autolensio team (ЕИК and a call). Unverified trips are listed too, and say so. */
  carrierVerified: boolean;
  stops: TripStop[];
  /** yyyy-MM-dd, the departure from the first stop. */
  departureDate: string;
  freeSpots: number;
  /** Cars the transporter carries in all; freeSpots never exceeds it. */
  capacity: number;
  /** Euro per car; null means the carrier did not state one (по договаряне). */
  pricePerCar: number | null;
}

/** TripContactResponse: what "Покажи контакта" reveals. */
export interface TripContact {
  companyName: string | null;
  phone: string | null;
  email: string;
}

/** A trip's stops in route order (the API sends positions; the order on the wire is not promised). */
export function sortedStops(trip: Pick<CarrierTrip, 'stops'>): TripStop[] {
  return [...trip.stops].sort((a, b) => a.position - b.position);
}

/** "Мюнхен → София": the two ends only, a card's title; the route line shows the stops between. */
export function tripTitle(trip: Pick<CarrierTrip, 'stops'>): string {
  const stops = sortedStops(trip);
  return stops.length === 0 ? '' : `${stops[0].city} → ${stops[stops.length - 1].city}`;
}

/** "Мюнхен → Виена → София": every stop, for labels. */
export function routeText(trip: Pick<CarrierTrip, 'stops'>): string {
  return sortedStops(trip)
    .map((stop) => stop.city)
    .join(' → ');
}

/** A phone number as a tel: link, or null when there is none to call. */
export function telHref(phone: string | null | undefined): string | null {
  const digits = phone?.replace(/[^\d+]/g, '') ?? '';
  return digits.replace(/\D/g, '').length >= 3 ? `tel:${digits}` : null;
}

/** "Курсове на превозвачи" filters: null is "any country" / "from today". */
export interface TripSearch {
  from: string | null;
  to: string | null;
  /** yyyy-MM-dd: trips leaving on this day or later. */
  after: string | null;
}

const COUNTRY_SET: ReadonlySet<string> = new Set(TRANSPORT_COUNTRIES);

function countryParam(value: string | null): string | null {
  const code = value?.trim().toUpperCase() ?? '';
  return COUNTRY_SET.has(code) ? code : null;
}

/** Reads the filters from the address, dropping anything the API would not take. */
export function parseTripSearch(params: URLSearchParams, today: string): TripSearch {
  const after = params.get('after');
  return {
    from: countryParam(params.get('from')),
    to: countryParam(params.get('to')),
    // A past day searches from today anyway (so does the API): keep the address honest.
    after: after && isValidIsoDate(after) && after > today ? after : null,
  };
}

/** The filters as query parameters, in a fixed order, leaving out the ones not set. */
export function tripSearchParams(search: TripSearch): URLSearchParams {
  const params = new URLSearchParams();
  if (search.from) params.set('from', search.from);
  if (search.to) params.set('to', search.to);
  if (search.after) params.set('after', search.after);
  return params;
}

export const hasTripFilters = (search: TripSearch): boolean => Boolean(search.from || search.to || search.after);

/** The search a load suggests: its countries, any day; the trips that fit its days are on the load itself. */
export const searchForLoad = (load: { fromCountry: string; toCountry: string }): TripSearch => ({
  from: load.fromCountry,
  to: load.toCountry,
  after: null,
});

/** The countries a new load starts with; a country left out keeps the editor's default. */
export interface LoadCountries {
  fromCountry?: string;
  toCountry?: string;
}

/** "?new=1&from=AT&to=BG": the editor panel for a new load on the way a search found empty. */
export function newLoadSearch(search: Pick<TripSearch, 'from' | 'to'>): string {
  const params = new URLSearchParams({ new: '1' });
  if (search.from) params.set('from', search.from);
  if (search.to) params.set('to', search.to);
  return `?${params.toString()}`;
}

/** Reads newLoadSearch back, dropping anything that isn't a country loads may use. */
export function newLoadCountries(params: URLSearchParams): LoadCountries {
  const countries: LoadCountries = {};
  const from = countryParam(params.get('from'));
  const to = countryParam(params.get('to'));
  if (from) countries.fromCountry = from;
  if (to) countries.toCountry = to;
  return countries;
}
