import i18n from '@/i18n';

/**
 * One place that decides how numbers, money and car names look. Pages used to format these
 * inline, each its own way — the same euro amount rendered as "€9,100", "€7.999", "12 397 €"
 * and "€ 130.000" depending on which card it sat in.
 */

const localeOf = (lang?: string) => ((lang ?? i18n.language) === 'en' ? 'en-GB' : 'bg-BG');

export const formatNumber = (value: number, lang?: string) =>
  new Intl.NumberFormat(localeOf(lang), { maximumFractionDigits: 0 }).format(Math.round(value));

/** "9 100 €" in Bulgarian, "€9,100" in English. */
export const formatEur = (value: number | null | undefined, lang?: string) =>
  value == null
    ? '—'
    : new Intl.NumberFormat(localeOf(lang), {
        style: 'currency',
        currency: 'EUR',
        maximumFractionDigits: 0,
      }).format(Math.round(value));

/** Like formatEur, but keeps cents when there are any: "450 €", "450,50 €" (a transport price per car). */
export const formatEurCents = (value: number, lang?: string) =>
  new Intl.NumberFormat(localeOf(lang), {
    style: 'currency',
    currency: 'EUR',
    minimumFractionDigits: Number.isInteger(value) ? 0 : 2,
    maximumFractionDigits: 2,
  }).format(value);

export const formatKm =(value: number, lang?: string) => `${formatNumber(value, lang)} km`;

/** "20 юли" / "20 Jul" — for chart ticks, where the year only adds noise. */
export const formatShortDate = (iso: string, lang?: string) =>
  new Date(iso).toLocaleDateString(localeOf(lang), { day: 'numeric', month: 'short' });

/** "септ. 26" / "Sep 26" — month ticks for monthly series. */
export const formatMonth = (iso: string, lang?: string) =>
  new Date(iso).toLocaleDateString(localeOf(lang), { month: 'short', year: '2-digit' });

/** "септември 2026" / "September 2026". */
export const formatMonthLong = (iso: string, lang?: string) =>
  new Date(iso).toLocaleDateString(localeOf(lang), { month: 'long', year: 'numeric' });

// Makes arrive lowercase from the catalog ("bmw", "alfa romeo", "mercedes-benz"). Capitalising
// only the first letter produced "Bmw" and "Alfa romeo"; these are written as the brands write them.
const MAKE_OVERRIDES: Record<string, string> = {
  bmw: 'BMW',
  vw: 'VW',
  mg: 'MG',
  ds: 'DS',
  gmc: 'GMC',
  byd: 'BYD',
  mini: 'MINI',
};

export const formatMake = (make: string) => {
  const key = make.trim().toLowerCase();
  if (MAKE_OVERRIDES[key]) return MAKE_OVERRIDES[key];
  // Leave mixed-case input alone — it was typed by someone who meant it.
  if (make !== key) return make;
  return key.replace(/(^|[\s-])([a-z])/g, (_, sep: string, ch: string) => sep + ch.toUpperCase());
};

/** Lower bound of a bucket label such as "4-5k", "12–14k", "250k+" or "160-180k", in units. */
export const bucketLowerBound = (label: string): number => {
  if (/^\s*</.test(label)) return 0; // "<5k" opens the axis
  const match = label.replace(/\s/g, '').match(/^(\d+(?:[.,]\d+)?)\s*(k)?/i);
  if (!match) return Number.POSITIVE_INFINITY;
  const base = parseFloat(match[1].replace(',', '.'));
  // "4-5k": the k sits on the upper bound but applies to both ends.
  const thousands = match[2] != null || /k\+?$/i.test(label.trim());
  return thousands ? base * 1000 : base;
};

/** Buckets in the order a reader expects on an axis: cheapest / lowest mileage first. */
export const sortByBucket = <T,>(items: T[], labelOf: (item: T) => string): T[] =>
  [...items].sort((a, b) => bucketLowerBound(labelOf(a)) - bucketLowerBound(labelOf(b)));

/**
 * Fuel and gearbox values come back in whatever case the source listing used ("Manual",
 * "plug-in"). Translation keys are lowercase, so normalise before looking them up.
 */
export const fuelKey = (fuel: string) => {
  const key = fuel.trim().toLowerCase();
  if (key === 'plug-in' || key === 'plug-in hybrid' || key === 'phev') return 'pluginHybrid';
  return key;
};

export const gearboxKey = (gearbox: string) => {
  const key = gearbox.trim().toLowerCase();
  return key === 'semi-automatic' ? 'semiAutomatic' : key;
};
