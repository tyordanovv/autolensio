/**
 * Trip dates are calendar days ("2026-12-12"), never instants: a trip leaves on a day, wherever
 * the phone is. Everything here works on ISO date strings in the device's local calendar, and
 * formats them as UTC so no time zone can shift a day.
 */

const pad = (n: number) => String(n).padStart(2, "0");

export function toIsoDate(date: Date): string {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

export function todayIso(now: Date = new Date()): string {
  return toIsoDate(now);
}

function parseIso(iso: string): number {
  const [y, m, d] = iso.split("-").map(Number);
  return Date.UTC(y, m - 1, d);
}

const DAY_MS = 86_400_000;

export function addDaysIso(iso: string, days: number): string {
  return new Date(parseIso(iso) + days * DAY_MS).toISOString().slice(0, 10);
}

/** Whole days from `from` to `to`: 1 when `to` is the next day, negative when it is earlier. */
export function daysBetween(from: string, to: string): number {
  return Math.round((parseIso(to) - parseIso(from)) / DAY_MS);
}

export function isValidIsoDate(iso: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(iso)) return false;
  const time = parseIso(iso);
  return !Number.isNaN(time) && new Date(time).toISOString().slice(0, 10) === iso;
}

/** ISO dates compare correctly as strings. */
export function isPast(iso: string, today: string): boolean {
  return iso < today;
}

/**
 * The date for "copy as a new trip": the same weekday, a week on at a time, until it is today or
 * later and after the original. Weekly runs are the norm, so last Friday's trip becomes this Friday's.
 */
export function nextWeeklyIso(sourceIso: string, today: string): string {
  let next = addDaysIso(sourceIso, 7);
  while (next < today) next = addDaysIso(next, 7);
  return next;
}

const formatters = new Map<string, Intl.DateTimeFormat>();

function format(iso: string, locale: string, options: Intl.DateTimeFormatOptions): string {
  const key = locale + JSON.stringify(options);
  let formatter = formatters.get(key);
  if (!formatter) {
    formatter = new Intl.DateTimeFormat(locale, { ...options, timeZone: "UTC" });
    formatters.set(key, formatter);
  }
  return formatter.format(parseIso(iso));
}

const capitalize = (text: string) => text.charAt(0).toLocaleUpperCase() + text.slice(1);

/** "Събота, 12 декември" / "Saturday 12 December": the heading of a trip card. */
export function formatTripDate(iso: string, locale: string): string {
  return capitalize(format(iso, locale, { weekday: "long", day: "numeric", month: "long" }));
}

/** "12.12.2026" / "12 Dec 2026": past trips, where the weekday no longer matters. */
export function formatShortDate(iso: string, locale: string): string {
  return format(iso, locale, { day: "numeric", month: "short", year: "numeric" });
}

/*
 * Short forms for the date block and compact lines ("пт", "18", "дек"). Spelled out rather than
 * taken from Intl: short Bulgarian months differ between ICU builds ("дек", "дек." or "12").
 */
const SHORT = {
  bg: {
    weekdays: ["нд", "пн", "вт", "ср", "чт", "пт", "сб"],
    months: ["яну", "фев", "мар", "апр", "май", "юни", "юли", "авг", "сеп", "окт", "ное", "дек"],
  },
  en: {
    weekdays: ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"],
    months: ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"],
  },
};

export interface DateParts {
  weekday: string;
  day: number;
  month: string;
}

/** The pieces of the date block on a trip card: weekday, day of month, month, all short. */
export function dateParts(iso: string, locale: string): DateParts {
  const date = new Date(parseIso(iso));
  const table = locale.startsWith("bg") ? SHORT.bg : SHORT.en;
  return { weekday: table.weekdays[date.getUTCDay()], day: date.getUTCDate(), month: table.months[date.getUTCMonth()] };
}

/** "пт, 18 дек" / "Fri 18 Dec": compact lines (card meta, sidebar, the editor's summary). */
export function formatDayShort(iso: string, locale: string): string {
  const { weekday, day, month } = dateParts(iso, locale);
  return locale.startsWith("bg") ? `${weekday}, ${day} ${month}` : `${weekday} ${day} ${month}`;
}

/** A pickup window: "18 дек", "17–19 дек", "30 дек – 2 яну" ("17–19 Dec" in English). */
export function formatDayRange(fromIso: string, toIso: string, locale: string): string {
  const from = dateParts(fromIso, locale);
  const to = dateParts(toIso, locale);
  if (fromIso === toIso) return `${from.day} ${from.month}`;
  if (fromIso.slice(0, 7) === toIso.slice(0, 7)) return `${from.day}–${to.day} ${to.month}`;
  return `${from.day} ${from.month} – ${to.day} ${to.month}`;
}

export interface RelativeDayCopy {
  relToday: string;
  relTomorrow: string;
  relInDays: (n: number) => string;
}

/** "днес", "утре", "след 5 дни" for the coming two weeks; null beyond that or in the past. */
export function relativeDay(iso: string, today: string, copy: RelativeDayCopy): string | null {
  const days = daysBetween(today, iso);
  if (days === 0) return copy.relToday;
  if (days === 1) return copy.relTomorrow;
  if (days > 1 && days <= 14) return copy.relInDays(days);
  return null;
}
