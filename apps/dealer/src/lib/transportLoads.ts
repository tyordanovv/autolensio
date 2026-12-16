/**
 * Loads ("заявки за превоз"): a car the dealer wants moved, posted for every carrier, those whose
 * trips pass by first. The form logic lives here, outside React, so it can be tested on its own.
 */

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

export const MAX_CAR_COUNT = 20;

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
  carDescription: string;
  carYear: number | null;
  carCount: number;
  /** Euro per car; null means no price stated. */
  pricePerCar: number | null;
  open: boolean;
  closedAt: string | null;
  /** How many carriers revealed the dealer's contact. */
  contactRevealCount: number | null;
  createdAt: string;
}

/** SaveLoadRequest. */
export interface SaveLoadRequest {
  fromCountry: string;
  fromCity: string;
  toCountry: string;
  toCity: string;
  pickupFrom: string;
  pickupTo: string;
  carDescription: string;
  carYear: number | null;
  carCount: number;
  pricePerCar: number | null;
}

/** The form as typed: every field a string, so half-typed input survives re-renders. */
export interface LoadForm {
  fromCountry: string;
  fromCity: string;
  toCountry: string;
  toCity: string;
  pickupFrom: string;
  pickupTo: string;
  carDescription: string;
  carYear: string;
  carCount: string;
  pricePerCar: string;
}

export type LoadFormField = keyof LoadForm;

/** i18n keys under transport.errors. */
export type LoadFormError = 'city' | 'car' | 'dates' | 'dateOrder' | 'past' | 'year' | 'count' | 'price';

/** Most loads are a car bought abroad coming home: from Germany to Bulgaria, one car. */
export const emptyLoadForm = (): LoadForm => ({
  fromCountry: 'DE',
  fromCity: '',
  toCountry: 'BG',
  toCity: '',
  pickupFrom: '',
  pickupTo: '',
  carDescription: '',
  carYear: '',
  carCount: '1',
  pricePerCar: '',
});

/** Today in the dealer's own time zone, as yyyy-MM-dd. */
export const todayIso = (now: Date = new Date()): string => {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
};

/** "450", "450,50", "1 200", "€ 450": what people type. Null for empty; NaN for anything else. */
export function parsePrice(text: string): number | null {
  const cleaned = text.replace(/[\s\u00a0\u202f]/g, '').replace(/€|eur(o)?|евро/gi, '');
  if (cleaned === '') return null;
  if (!/^\d{1,6}([.,]\d{1,2})?$/.test(cleaned)) return NaN;
  return Number(cleaned.replace(',', '.'));
}

export function validateLoadForm(form: LoadForm, today: string): Partial<Record<LoadFormField, LoadFormError>> {
  const errors: Partial<Record<LoadFormField, LoadFormError>> = {};
  if (!form.fromCity.trim()) errors.fromCity = 'city';
  if (!form.toCity.trim()) errors.toCity = 'city';
  if (!form.carDescription.trim()) errors.carDescription = 'car';

  if (!form.pickupFrom) errors.pickupFrom = 'dates';
  if (!form.pickupTo) errors.pickupTo = 'dates';
  else if (form.pickupFrom && form.pickupTo < form.pickupFrom) errors.pickupTo = 'dateOrder';
  else if (form.pickupTo < today) errors.pickupTo = 'past';

  if (form.carYear.trim()) {
    const year = Number(form.carYear.trim());
    if (!Number.isInteger(year) || year < 1950 || year > new Date().getFullYear() + 1) errors.carYear = 'year';
  }
  const count = Number(form.carCount);
  if (!Number.isInteger(count) || count < 1 || count > MAX_CAR_COUNT) errors.carCount = 'count';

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
    carDescription: form.carDescription.trim(),
    carYear: form.carYear.trim() ? Number(form.carYear.trim()) : null,
    carCount: Number(form.carCount),
    pricePerCar: parsePrice(form.pricePerCar),
  };
}

export type LoadStatus = 'open' | 'expired' | 'closed';

/** Open loads whose last pickup day has passed no longer reach carriers: say so. */
export function loadStatus(load: Pick<TransportLoad, 'open' | 'pickupTo'>, today: string): LoadStatus {
  if (!load.open) return 'closed';
  return load.pickupTo < today ? 'expired' : 'open';
}
