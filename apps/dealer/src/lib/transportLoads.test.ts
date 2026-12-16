/// <reference types="node" />
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import {
  FREQUENT_TRANSPORT_COUNTRIES,
  TRANSPORT_COUNTRIES,
  emptyLoadForm,
  loadStatus,
  parsePrice,
  toSaveLoadRequest,
  validateLoadForm,
  type LoadForm,
} from './transportLoads';

const TODAY = '2026-12-15';

const filled = (patch: Partial<LoadForm> = {}): LoadForm => ({
  ...emptyLoadForm(),
  fromCity: ' Мюнхен ',
  toCity: 'София',
  pickupFrom: '2026-12-17',
  pickupTo: '2026-12-19',
  carDescription: 'BMW 320d Touring ',
  ...patch,
});

describe('transport countries', () => {
  it('are exactly the ones the API accepts', () => {
    // The API's list, read as text: the contract this test pins.
    const java = readFileSync(
      resolve(
        __dirname,
        '../../../../services/api/src/main/java/com/autolendio/autolendio_analytics/domain/model/transport/SupportedCountries.java',
      ),
      'utf8',
    );
    const block = java.slice(java.indexOf('Set.of('), java.indexOf(');', java.indexOf('Set.of(')));
    const apiCodes = [...block.matchAll(/"([A-Z]{2})"/g)].map((m) => m[1]).sort();
    expect([...TRANSPORT_COUNTRIES].sort()).toEqual(apiCodes);
    for (const code of FREQUENT_TRANSPORT_COUNTRIES) expect(TRANSPORT_COUNTRIES).toContain(code);
  });
});

describe('validateLoadForm', () => {
  it('accepts a complete form', () => {
    expect(validateLoadForm(filled(), TODAY)).toEqual({});
  });

  it('asks for the cities, the car and both pickup days', () => {
    expect(validateLoadForm(emptyLoadForm(), TODAY)).toEqual({
      fromCity: 'city',
      toCity: 'city',
      carDescription: 'car',
      pickupFrom: 'dates',
      pickupTo: 'dates',
    });
  });

  it('rejects a window that ends before it starts, or is over', () => {
    expect(validateLoadForm(filled({ pickupTo: '2026-12-16' }), TODAY).pickupTo).toBe('dateOrder');
    expect(validateLoadForm(filled({ pickupFrom: '2026-12-10', pickupTo: '2026-12-14' }), TODAY).pickupTo).toBe('past');
  });

  it('lets a window that has already opened through', () => {
    expect(validateLoadForm(filled({ pickupFrom: '2026-12-14', pickupTo: '2026-12-16' }), TODAY)).toEqual({});
  });

  it('checks year, count and price', () => {
    const errors = validateLoadForm(filled({ carYear: '19', carCount: '21', pricePerCar: '1.200' }), TODAY);
    expect(errors).toEqual({ carYear: 'year', carCount: 'count', pricePerCar: 'price' });
  });
});

describe('toSaveLoadRequest', () => {
  it('trims text and turns empty optional fields into null', () => {
    expect(toSaveLoadRequest(filled({ pricePerCar: '450,50', carCount: '2' }))).toEqual({
      fromCountry: 'DE',
      fromCity: 'Мюнхен',
      toCountry: 'BG',
      toCity: 'София',
      pickupFrom: '2026-12-17',
      pickupTo: '2026-12-19',
      carDescription: 'BMW 320d Touring',
      carYear: null,
      carCount: 2,
      pricePerCar: 450.5,
    });
  });
});

describe('parsePrice', () => {
  it('reads what people type', () => {
    expect(parsePrice('')).toBeNull();
    expect(parsePrice('1 200')).toBe(1200);
    expect(parsePrice('€ 450')).toBe(450);
    expect(parsePrice('abc')).toBeNaN();
  });
});

describe('loadStatus', () => {
  it('tells open, expired and closed apart', () => {
    expect(loadStatus({ open: true, pickupTo: TODAY }, TODAY)).toBe('open');
    expect(loadStatus({ open: true, pickupTo: '2026-12-14' }, TODAY)).toBe('expired');
    expect(loadStatus({ open: false, pickupTo: '2026-12-20' }, TODAY)).toBe('closed');
  });
});
