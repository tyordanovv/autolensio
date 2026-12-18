/**
 * Loads ("заявки за превоз"): the cars a dealer wants moved, posted for every carrier, those whose
 * trips pass by first. One load holds several cars as lines (a model, its year, how many of it,
 * whether they run).
 * The form logic lives here, outside React, so it can be tested on its own.
 */
import { todayIso } from './transportDates';

export { todayIso };

/**
 * The countries a load may start or end in. Must equal the API's SupportedCountries
 * (services/api/.../domain/model/transport/SupportedCountries.java) and the carrier app's
 * SUPPORTED_COUNTRIES; transportLoads.test.ts reads the API file and fails when they drift.
 */
export const TRANSPORT_COUNTRIES = [
  'AT', 'BE', 'BG', 'HR', 'CY', 'CZ', 'DK', 'EE', 'FI', 'FR', 'DE', 'GR', 'HU', 'IE',
  'IT', 'LV', 'LT', 'LU', 'MT', 'NL', 'PL', 'PT', 'RO', 'SK', 'SI', 'ES', 'SE',
  'NO', 'CH', 'IS', 'LI', 'GB',
  'RS', 'MK', 'BA', 'ME', 'AL',
] as const;

/** Where Bulgarian dealers buy and sell most: listed first. */
export const FREQUENT_TRANSPORT_COUNTRIES = ['BG', 'DE', 'AT', 'IT', 'NL', 'BE', 'FR'] as const;

/** Cars in one load, every line together. Must equal the API's TransportLoad.MAX_CAR_COUNT (pinned by the test). */
export const MAX_CAR_COUNT = 20;
export const DESCRIPTION_MAX_LENGTH = 120;
export const CITY_MAX_LENGTH = 100;
/** Days the editor's strip offers; later days go through "Друга дата". */
export const PICKUP_STRIP_DAYS = 21;

const displayNames = new Map<string, Intl.DisplayNames | null>();

export function countryName(code: string, lang: string): string {
  const key = lang === 'en' ? 'en' : 'bg';
  if (!displayNames.has(key)) {
    try {
      displayNames.set(key, new Intl.DisplayNames([key], { type: 'region' }));
    } catch {
      displayNames.set(key, null);
    }
  }
  return displayNames.get(key)?.of(code) ?? code;
}

/**
 * A few big pickup and drop-off cities per frequent country, offered as typing suggestions (the
 * carrier app offers the same). Only a convenience: any city can be typed.
 */
const CITY_SEEDS: Record<string, { bg: string[]; en: string[] }> = {
  BG: {
    bg: ['София', 'Пловдив', 'Варна', 'Бургас', 'Русе', 'Стара Загора'],
    en: ['Sofia', 'Plovdiv', 'Varna', 'Burgas', 'Ruse', 'Stara Zagora'],
  },
  DE: {
    bg: ['Мюнхен', 'Берлин', 'Хамбург', 'Франкфурт', 'Щутгарт', 'Кьолн'],
    en: ['Munich', 'Berlin', 'Hamburg', 'Frankfurt', 'Stuttgart', 'Cologne'],
  },
  AT: { bg: ['Виена', 'Грац', 'Линц', 'Залцбург'], en: ['Vienna', 'Graz', 'Linz', 'Salzburg'] },
  IT: { bg: ['Милано', 'Торино', 'Верона', 'Болоня', 'Рим'], en: ['Milan', 'Turin', 'Verona', 'Bologna', 'Rome'] },
  NL: { bg: ['Амстердам', 'Ротердам', 'Утрехт', 'Айндховен'], en: ['Amsterdam', 'Rotterdam', 'Utrecht', 'Eindhoven'] },
  BE: { bg: ['Брюксел', 'Антверпен', 'Гент', 'Лиеж'], en: ['Brussels', 'Antwerp', 'Ghent', 'Liège'] },
  FR: { bg: ['Париж', 'Лион', 'Страсбург', 'Марсилия'], en: ['Paris', 'Lyon', 'Strasbourg', 'Marseille'] },
};

/** The dealer's own earlier cities for this country first, then the seed list, without repeats. */
export function citySuggestions(code: string, lang: string, used: readonly string[] = []): string[] {
  const seed = CITY_SEEDS[code]?.[lang === 'en' ? 'en' : 'bg'] ?? [];
  const seen = new Set<string>();
  const result: string[] = [];
  for (const city of [...used, ...seed]) {
    const key = city.trim().toLocaleLowerCase();
    if (key && !seen.has(key)) {
      seen.add(key);
      result.push(city.trim());
    }
  }
  return result;
}

/** Earlier cities per country, from the dealer's own loads: they post the same ways again. */
export function usedCities(loads: readonly TransportLoad[]): Map<string, string[]> {
  const byCountry = new Map<string, string[]>();
  const add = (code: string, city: string) => byCountry.set(code, [...(byCountry.get(code) ?? []), city]);
  for (const load of loads) {
    add(load.fromCountry, load.fromCity);
    add(load.toCountry, load.toCity);
  }
  return byCountry;
}

/** One line of a load: a model as the dealer writes it, its year (null when left out), how many of it. */
export interface LoadCar {
  description: string;
  year: number | null;
  count: number;
  /**
   * Whether these cars can be driven onto the transporter (false: they have to be winched). The
   * API requires it on every save; null only on lines saved before dealers were asked (V48).
   */
  drivable: boolean | null;
}

/** LoadResponse from /api/transport/loads (the dealer's own list). */
export interface TransportLoad {
  id: number;
  fromCountry: string;
  fromCity: string;
  toCountry: string;
  toCity: string;
  /** yyyy-MM-dd */
  pickupFrom: string;
  pickupTo: string;
  /** In the dealer's order. */
  cars: LoadCar[];
  /** Every line's count added up. */
  carCount: number;
  /** Euro per car; null means no price stated. */
  pricePerCar: number | null;
  open: boolean;
  closedAt: string | null;
  /** How many carriers revealed the dealer's contact. */
  contactRevealCount: number | null;
  /**
   * Carriers' trips that fit this load (route, pickup days, a free spot), soonest first: what the
   * card's "N курса минават оттам" counts. Empty once the load is closed or its pickup days are over.
   */
  matchingTripIds: number[];
  createdAt: string;
}

/** SaveLoadRequest. Every car line's `drivable` must be answered: the API refuses null with a 400. */
export interface SaveLoadRequest {
  fromCountry: string;
  fromCity: string;
  toCountry: string;
  toCity: string;
  pickupFrom: string;
  pickupTo: string;
  cars: LoadCar[];
  pricePerCar: number | null;
}

/** A car line as typed: text stays text so half-typed input survives re-renders. */
export interface CarLineForm {
  /** Stable React key and error key; never sent. */
  key: string;
  description: string;
  year: string;
  count: number;
  /** Null until the dealer answers: nothing is chosen for them. */
  drivable: boolean | null;
}

export interface LoadForm {
  fromCountry: string;
  fromCity: string;
  toCountry: string;
  toCity: string;
  pickupFrom: string;
  pickupTo: string;
  cars: CarLineForm[];
  pricePerCar: string;
}

/** i18n keys under transport.errors. */
export type LoadFormError = 'city' | 'car' | 'dates' | 'dateOrder' | 'past' | 'year' | 'drivable' | 'total' | 'price';

/**
 * Errors by field: `fromCity`, `toCity`, `pickup`, `cars` (the total), `pricePerCar`, and per car
 * line `car:<key>:description` / `car:<key>:year` / `car:<key>:drivable`, in the order the form
 * shows them.
 */
export type LoadFormErrors = Record<string, LoadFormError>;

export const carErrorKey = (key: string, field: 'description' | 'year' | 'drivable') => `car:${key}:${field}`;

let lineSeq = 0;

export function newCarLine(patch: Partial<Omit<CarLineForm, 'key'>> = {}): CarLineForm {
  lineSeq += 1;
  return { key: `car-${lineSeq}`, description: '', year: '', count: 1, drivable: null, ...patch };
}

/** Most loads are cars bought abroad coming home: from Germany to Bulgaria. */
export const emptyLoadForm = (): LoadForm => ({
  fromCountry: 'DE',
  fromCity: '',
  toCountry: 'BG',
  toCity: '',
  pickupFrom: '',
  pickupTo: '',
  cars: [newCarLine()],
  pricePerCar: '',
});

export const carTotal = (cars: readonly { count: number }[]): number => cars.reduce((sum, car) => sum + car.count, 0);

const priceText = (price: number | null): string => (price === null ? '' : String(price).replace('.', ','));

/**
 * A load as a form. Editing keeps everything; copying keeps the way, the cars and the price but
 * not the days, which have usually passed. A line saved before dealers were asked whether it is
 * drivable comes back unanswered, so it has to be answered before the next save.
 */
export function loadToForm(load: TransportLoad, mode: 'edit' | 'copy'): LoadForm {
  return {
    fromCountry: load.fromCountry,
    fromCity: load.fromCity,
    toCountry: load.toCountry,
    toCity: load.toCity,
    pickupFrom: mode === 'edit' ? load.pickupFrom : '',
    pickupTo: mode === 'edit' ? load.pickupTo : '',
    cars: load.cars.map((car) =>
      newCarLine({
        description: car.description,
        year: car.year === null ? '' : String(car.year),
        count: car.count,
        drivable: car.drivable,
      }),
    ),
    pricePerCar: priceText(load.pricePerCar),
  };
}

/** "450", "450,50", "1 200", "€ 450": what people type. Null for empty; NaN for anything else. */
export function parsePrice(text: string): number | null {
  const cleaned = text.replace(/[\s\u00a0\u202f]/g, '').replace(/€|eur(o)?|евро/gi, '');
  if (cleaned === '') return null;
  if (!/^\d{1,6}([.,]\d{1,2})?$/.test(cleaned)) return NaN;
  return Number(cleaned.replace(',', '.'));
}

export function validateLoadForm(form: LoadForm, today: string): LoadFormErrors {
  const errors: LoadFormErrors = {};
  if (!form.fromCity.trim()) errors.fromCity = 'city';
  if (!form.toCity.trim()) errors.toCity = 'city';

  if (!form.pickupFrom || !form.pickupTo) errors.pickup = 'dates';
  else if (form.pickupTo < form.pickupFrom) errors.pickup = 'dateOrder';
  else if (form.pickupTo < today) errors.pickup = 'past';

  const lastYear = new Date().getFullYear() + 1;
  for (const car of form.cars) {
    if (!car.description.trim()) errors[carErrorKey(car.key, 'description')] = 'car';
    if (car.year.trim()) {
      const year = Number(car.year.trim());
      if (!Number.isInteger(year) || year < 1950 || year > lastYear) errors[carErrorKey(car.key, 'year')] = 'year';
    }
    if (car.drivable === null) errors[carErrorKey(car.key, 'drivable')] = 'drivable';
  }
  const total = carTotal(form.cars);
  if (form.cars.length === 0 || total < 1 || total > MAX_CAR_COUNT) errors.cars = 'total';

  const price = parsePrice(form.pricePerCar);
  if (price !== null && Number.isNaN(price)) errors.pricePerCar = 'price';
  return errors;
}

/** Only call once validateLoadForm returned no errors. */
export function toSaveLoadRequest(form: LoadForm): SaveLoadRequest {
  return {
    fromCountry: form.fromCountry,
    fromCity: form.fromCity.trim(),
    toCountry: form.toCountry,
    toCity: form.toCity.trim(),
    pickupFrom: form.pickupFrom,
    pickupTo: form.pickupTo,
    cars: form.cars.map((car) => ({
      description: car.description.trim(),
      year: car.year.trim() ? Number(car.year.trim()) : null,
      count: car.count,
      drivable: car.drivable,
    })),
    pricePerCar: parsePrice(form.pricePerCar),
  };
}

export type LoadStatus = 'open' | 'expired' | 'closed';

/** Open loads whose last pickup day has passed no longer reach carriers: say so. */
export function loadStatus(load: Pick<TransportLoad, 'open' | 'pickupTo'>, today: string): LoadStatus {
  if (!load.open) return 'closed';
  return load.pickupTo < today ? 'expired' : 'open';
}

/** "Мюнхен → София": a card's title. */
export const loadTitle = (load: Pick<TransportLoad, 'fromCity' | 'toCity'>): string => `${load.fromCity} → ${load.toCity}`;

/** "BMW 320d Touring 2019": a car line as one phrase. */
export const carText = (car: LoadCar): string => (car.year ? `${car.description} ${car.year}` : car.description);

/** "BMW 320d Touring 2019, 2 × VW Golf 8": a load's cars in one line, for confirmations. */
export const carsText = (cars: readonly LoadCar[]): string =>
  cars.map((car) => (car.count > 1 ? `${car.count} × ${carText(car)}` : carText(car))).join(', ');
