/// <reference types="node" />
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import { formatDayRange, pickPickupDay, pickupTiming } from './transportDates';
import {
  DESCRIPTION_MAX_LENGTH,
  FREQUENT_TRANSPORT_COUNTRIES,
  MAX_CAR_COUNT,
  TRANSPORT_COUNTRIES,
  carErrorKey,
  carTotal,
  carsText,
  citySuggestions,
  emptyLoadForm,
  loadStatus,
  loadToForm,
  newCarLine,
  parsePrice,
  toSaveLoadRequest,
  validateLoadForm,
  type LoadForm,
  type TransportLoad,
} from './transportLoads';

const TODAY = '2026-12-15';
const API_TRANSPORT = '../../../../services/api/src/main/java/com/autolendio/autolendio_analytics/domain/model/transport';

const readApi = (file: string) => readFileSync(resolve(__dirname, API_TRANSPORT, file), 'utf8');

const filled = (patch: Partial<LoadForm> = {}): LoadForm => ({
  ...emptyLoadForm(),
  fromCity: ' Мюнхен ',
  toCity: 'София',
  pickupFrom: '2026-12-17',
  pickupTo: '2026-12-19',
  cars: [newCarLine({ description: 'BMW 320d Touring ', year: '2019', drivable: true })],
  ...patch,
});

const load = (patch: Partial<TransportLoad> = {}): TransportLoad => ({
  id: 7,
  fromCountry: 'DE',
  fromCity: 'Мюнхен',
  toCountry: 'BG',
  toCity: 'София',
  pickupFrom: '2026-12-17',
  pickupTo: '2026-12-19',
  cars: [
    { description: 'BMW 320d Touring', year: 2019, count: 1, drivable: true },
    { description: 'VW Golf 8', year: null, count: 2, drivable: false },
  ],
  carCount: 3,
  pricePerCar: 450.5,
  open: true,
  closedAt: null,
  contactRevealCount: 0,
  matchingTripIds: [],
  createdAt: '2026-12-14T09:00:00Z',
  ...patch,
});

describe('the contract with the API', () => {
  it('offers exactly the countries the API accepts', () => {
    const java = readApi('SupportedCountries.java');
    const block = java.slice(java.indexOf('Set.of('), java.indexOf(');', java.indexOf('Set.of(')));
    const apiCodes = [...block.matchAll(/"([A-Z]{2})"/g)].map((m) => m[1]).sort();
    expect([...TRANSPORT_COUNTRIES].sort()).toEqual(apiCodes);
    for (const code of FREQUENT_TRANSPORT_COUNTRIES) expect(TRANSPORT_COUNTRIES).toContain(code);
  });

  it('allows as many cars, and as long a description, as the API', () => {
    const java = readApi('TransportLoad.java');
    expect(java).toMatch(new RegExp(`MAX_CAR_COUNT = ${MAX_CAR_COUNT};`));
    expect(java).toMatch(new RegExp(`DESCRIPTION_MAX_LENGTH = ${DESCRIPTION_MAX_LENGTH};`));
  });
});

describe('validateLoadForm', () => {
  it('accepts a complete form', () => {
    expect(validateLoadForm(filled(), TODAY)).toEqual({});
  });

  it('asks for both cities, the pickup days, what each car is and whether it runs', () => {
    const form = emptyLoadForm();
    expect(validateLoadForm(form, TODAY)).toEqual({
      fromCity: 'city',
      toCity: 'city',
      pickup: 'dates',
      [carErrorKey(form.cars[0].key, 'description')]: 'car',
      [carErrorKey(form.cars[0].key, 'drivable')]: 'drivable',
    });
  });

  it('never answers "is it drivable" for the dealer, and takes either answer', () => {
    expect(newCarLine().drivable).toBeNull();
    const line = (drivable: boolean | null) => newCarLine({ description: 'VW Golf 8', drivable });
    expect(validateLoadForm(filled({ cars: [line(true), line(false)] }), TODAY)).toEqual({});
    const unanswered = line(null);
    expect(validateLoadForm(filled({ cars: [line(true), unanswered] }), TODAY)).toEqual({
      [carErrorKey(unanswered.key, 'drivable')]: 'drivable',
    });
  });

  it('rejects a window that ends before it starts, or is over', () => {
    expect(validateLoadForm(filled({ pickupTo: '2026-12-16' }), TODAY).pickup).toBe('dateOrder');
    expect(validateLoadForm(filled({ pickupFrom: '2026-12-10', pickupTo: '2026-12-14' }), TODAY).pickup).toBe('past');
  });

  it('lets a window that has already opened through', () => {
    expect(validateLoadForm(filled({ pickupFrom: '2026-12-14', pickupTo: '2026-12-16' }), TODAY)).toEqual({});
  });

  it('checks every car line on its own', () => {
    const good = newCarLine({ description: 'Audi A4', year: '2020', drivable: true });
    const noName = newCarLine({ description: '  ', year: '2021', drivable: false });
    const badYear = newCarLine({ description: 'Škoda Octavia', year: '19' });
    const errors = validateLoadForm(filled({ cars: [good, noName, badYear] }), TODAY);
    expect(errors).toEqual({
      [carErrorKey(noName.key, 'description')]: 'car',
      [carErrorKey(badYear.key, 'year')]: 'year',
      [carErrorKey(badYear.key, 'drivable')]: 'drivable',
    });
    // In the order the form shows them: the first one gets the focus.
    expect(Object.keys(errors)).toEqual([
      carErrorKey(noName.key, 'description'),
      carErrorKey(badYear.key, 'year'),
      carErrorKey(badYear.key, 'drivable'),
    ]);
  });

  it('holds twenty cars in all, however they are split into lines', () => {
    const lines = (...counts: number[]) => counts.map((count) => newCarLine({ description: 'VW Passat', count, drivable: true }));
    expect(validateLoadForm(filled({ cars: lines(8, 12) }), TODAY)).toEqual({});
    expect(validateLoadForm(filled({ cars: lines(8, 12, 1) }), TODAY).cars).toBe('total');
    expect(validateLoadForm(filled({ cars: [] }), TODAY).cars).toBe('total');
  });

  it('checks the price', () => {
    expect(validateLoadForm(filled({ pricePerCar: '1.200' }), TODAY).pricePerCar).toBe('price');
    expect(validateLoadForm(filled({ pricePerCar: '450,50' }), TODAY)).toEqual({});
  });
});

describe('toSaveLoadRequest', () => {
  it('trims text, keeps the car lines in order and turns empty optional fields into null', () => {
    const form = filled({
      pricePerCar: '450,50',
      cars: [
        newCarLine({ description: ' BMW 320d Touring ', year: '2019', drivable: true }),
        newCarLine({ description: 'VW Golf 8', count: 2, drivable: false }),
      ],
    });
    expect(toSaveLoadRequest(form)).toEqual({
      fromCountry: 'DE',
      fromCity: 'Мюнхен',
      toCountry: 'BG',
      toCity: 'София',
      pickupFrom: '2026-12-17',
      pickupTo: '2026-12-19',
      cars: [
        { description: 'BMW 320d Touring', year: 2019, count: 1, drivable: true },
        { description: 'VW Golf 8', year: null, count: 2, drivable: false },
      ],
      pricePerCar: 450.5,
    });
  });
});

describe('loadToForm', () => {
  it('editing keeps everything, the price written the way people type it', () => {
    const form = loadToForm(load(), 'edit');
    expect(form).toMatchObject({ fromCity: 'Мюнхен', pickupFrom: '2026-12-17', pickupTo: '2026-12-19', pricePerCar: '450,5' });
    expect(form.cars.map(({ description, year, count, drivable }) => ({ description, year, count, drivable }))).toEqual([
      { description: 'BMW 320d Touring', year: '2019', count: 1, drivable: true },
      { description: 'VW Golf 8', year: '', count: 2, drivable: false },
    ]);
    expect(new Set(form.cars.map((car) => car.key)).size).toBe(2);
  });

  it('a line saved before dealers were asked comes back unanswered, so the next save asks', () => {
    const older = load({ cars: [{ description: 'BMW 320d Touring', year: 2019, count: 1, drivable: null }], carCount: 1 });
    const form = loadToForm(older, 'edit');
    expect(form.cars[0].drivable).toBeNull();
    expect(validateLoadForm(form, TODAY)).toEqual({ [carErrorKey(form.cars[0].key, 'drivable')]: 'drivable' });
  });

  it('copying keeps the way, the cars and the price but asks for new days', () => {
    const form = loadToForm(load({ pricePerCar: null }), 'copy');
    expect(form).toMatchObject({ pickupFrom: '', pickupTo: '', pricePerCar: '', toCity: 'София' });
    expect(carTotal(form.cars)).toBe(3);
  });

  it('round-trips through the request unchanged', () => {
    const original = load();
    const request = toSaveLoadRequest(loadToForm(original, 'edit'));
    expect(request.cars).toEqual(original.cars);
    expect(request.pricePerCar).toBe(original.pricePerCar);
  });
});

describe('parsePrice', () => {
  it('reads what people type', () => {
    expect(parsePrice('')).toBeNull();
    expect(parsePrice('1 200')).toBe(1200);
    expect(parsePrice('€ 450')).toBe(450);
    expect(parsePrice('450 евро')).toBe(450);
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

describe('carsText', () => {
  it('names every car once, with how many when there are several', () => {
    expect(carsText(load().cars)).toBe('BMW 320d Touring 2019, 2 × VW Golf 8');
  });
});

describe('citySuggestions', () => {
  it("puts the dealer's own cities first, without repeats", () => {
    const cities = citySuggestions('DE', 'bg', ['Аугсбург', 'мюнхен ']);
    expect(cities.slice(0, 3)).toEqual(['Аугсбург', 'мюнхен', 'Берлин']);
    expect(cities).not.toContain('Мюнхен');
  });

  it('offers nothing it does not know, so any city can still be typed', () => {
    expect(citySuggestions('LI', 'bg')).toEqual([]);
  });
});

describe('the day strip', () => {
  it('makes one tap a day and two taps a window', () => {
    const one = pickPickupDay({ from: '', to: '' }, '2026-12-17');
    expect(one).toEqual({ from: '2026-12-17', to: '2026-12-17' });
    const two = pickPickupDay(one, '2026-12-19');
    expect(two).toEqual({ from: '2026-12-17', to: '2026-12-19' });
    expect(pickPickupDay(two, '2026-12-18')).toEqual({ from: '2026-12-18', to: '2026-12-18' });
    expect(pickPickupDay(one, '2026-12-16')).toEqual({ from: '2026-12-16', to: '2026-12-16' });
  });

  it('says where today falls against the window', () => {
    expect(pickupTiming('2026-12-17', '2026-12-19', TODAY)).toEqual({ kind: 'in', days: 2 });
    expect(pickupTiming('2026-12-15', '2026-12-15', TODAY)).toEqual({ kind: 'today' });
    expect(pickupTiming('2026-12-15', '2026-12-18', TODAY)).toEqual({ kind: 'fromToday' });
    expect(pickupTiming('2026-12-13', '2026-12-17', TODAY)).toEqual({ kind: 'left', days: 3 });
    expect(pickupTiming('2026-12-13', '2026-12-15', TODAY)).toEqual({ kind: 'lastDay' });
    expect(pickupTiming('2026-12-10', '2026-12-14', TODAY)).toEqual({ kind: 'over' });
  });

  it('writes windows short', () => {
    expect(formatDayRange('2026-12-17', '2026-12-17', 'bg')).toBe('17 дек');
    expect(formatDayRange('2026-12-17', '2026-12-19', 'bg')).toBe('17–19 дек');
    expect(formatDayRange('2026-12-30', '2027-01-02', 'en')).toBe('30 Dec – 2 Jan');
  });
});
