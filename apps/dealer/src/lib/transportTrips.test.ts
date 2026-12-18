/// <reference types="node" />
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import {
  hasTripFilters,
  newLoadCountries,
  newLoadSearch,
  parseTripSearch,
  routeText,
  searchForLoad,
  sortedStops,
  telHref,
  tripSearchParams,
  tripTitle,
  type CarrierTrip,
  type TripContact,
} from './transportTrips';

const TODAY = '2026-12-18';
const API_RESPONSES =
  '../../../../services/api/src/main/java/com/autolendio/autolendio_analytics/adapter/in/web/dto/response/transport';

/** The component names of a Java record, read from its source. */
function recordFields(file: string): string[] {
  const java = readFileSync(resolve(__dirname, API_RESPONSES, file), 'utf8')
    // Comments may hold words that look like fields.
    .replace(/\/\*[\s\S]*?\*\//g, '')
    .replace(/\/\/.*$/gm, '');
  const header = java.slice(java.indexOf('record'), java.indexOf(') {'));
  return [...header.matchAll(/(\w+)\s*(?:,|$)/g)].map((m) => m[1]).filter((name) => name !== 'record');
}

const trip = (patch: Partial<CarrierTrip> = {}): CarrierTrip => ({
  id: 3,
  carrierCompanyName: 'Транс Логистик ООД',
  carrierCity: 'Пловдив',
  carrierVerified: true,
  // Out of order on purpose: positions decide the route, not the order on the wire.
  stops: [
    { position: 2, countryCode: 'BG', city: 'София' },
    { position: 0, countryCode: 'DE', city: 'Мюнхен' },
    { position: 1, countryCode: 'AT', city: 'Виена' },
  ],
  departureDate: '2026-12-20',
  freeSpots: 3,
  capacity: 8,
  pricePerCar: 450,
  ...patch,
});

const params = (query: string) => new URLSearchParams(query);

describe('the contract with the API', () => {
  it('reads only fields the trip response has', () => {
    const fields = recordFields('TripResponse.java');
    const used: (keyof CarrierTrip)[] = [
      'id',
      'carrierCompanyName',
      'carrierCity',
      'carrierVerified',
      'stops',
      'departureDate',
      'freeSpots',
      'capacity',
      'pricePerCar',
    ];
    for (const field of used) expect(fields).toContain(field);
    expect(recordFields('TripStopResponse.java')).toEqual(['position', 'countryCode', 'city']);
  });

  it('reads only fields the contact response has', () => {
    const used: (keyof TripContact)[] = ['companyName', 'phone', 'email'];
    expect(recordFields('TripContactResponse.java')).toEqual(used);
  });
});

describe('a trip on a card', () => {
  it('follows the stop positions', () => {
    expect(sortedStops(trip()).map((stop) => stop.city)).toEqual(['Мюнхен', 'Виена', 'София']);
    expect(tripTitle(trip())).toBe('Мюнхен → София');
    expect(routeText(trip())).toBe('Мюнхен → Виена → София');
  });

  it('calls a phone written any way, and nothing that is not a number', () => {
    expect(telHref('+359 88 123 4567')).toBe('tel:+359881234567');
    expect(telHref('088/123-45-67')).toBe('tel:0881234567');
    expect(telHref(null)).toBeNull();
    expect(telHref('няма')).toBeNull();
  });
});

describe('the search in the address', () => {
  it('reads countries in any case and drops what the API would refuse', () => {
    expect(parseTripSearch(params('from=de&to=BG'), TODAY)).toEqual({ from: 'DE', to: 'BG', after: null });
    expect(parseTripSearch(params('from=XX&to='), TODAY)).toEqual({ from: null, to: null, after: null });
  });

  it('keeps only a real day after today: today, a past day or nonsense search from today', () => {
    expect(parseTripSearch(params('after=2026-12-20'), TODAY).after).toBe('2026-12-20');
    expect(parseTripSearch(params(`after=${TODAY}`), TODAY).after).toBeNull();
    expect(parseTripSearch(params('after=2026-12-01'), TODAY).after).toBeNull();
    expect(parseTripSearch(params('after=2026-02-30'), TODAY).after).toBeNull();
    expect(parseTripSearch(params('after=soon'), TODAY).after).toBeNull();
  });

  it('writes back only the filters that are set, in a fixed order', () => {
    expect(tripSearchParams({ from: null, to: 'BG', after: '2026-12-20' }).toString()).toBe('to=BG&after=2026-12-20');
    expect(tripSearchParams({ from: null, to: null, after: null }).toString()).toBe('');
    const search = { from: 'DE', to: 'BG', after: '2026-12-21' };
    expect(parseTripSearch(tripSearchParams(search), TODAY)).toEqual(search);
  });

  it('knows when anything narrows the list', () => {
    expect(hasTripFilters({ from: null, to: null, after: null })).toBe(false);
    expect(hasTripFilters({ from: null, to: null, after: '2026-12-20' })).toBe(true);
  });

  it("searches a load's way on any day", () => {
    expect(searchForLoad({ fromCountry: 'IT', toCountry: 'BG' })).toEqual({ from: 'IT', to: 'BG', after: null });
  });
});

describe('a new load from an empty search', () => {
  it('opens the editor on the countries searched', () => {
    expect(newLoadSearch({ from: 'AT', to: 'BG' })).toBe('?new=1&from=AT&to=BG');
    expect(newLoadSearch({ from: null, to: 'BG' })).toBe('?new=1&to=BG');
    expect(newLoadCountries(params('new=1&from=AT&to=BG'))).toEqual({ fromCountry: 'AT', toCountry: 'BG' });
  });

  it("leaves the editor's defaults for a country missing or made up", () => {
    expect(newLoadCountries(params('new=1&to=BG'))).toEqual({ toCountry: 'BG' });
    expect(newLoadCountries(params('new=1&from=ZZ'))).toEqual({});
  });
});
