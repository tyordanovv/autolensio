/**
 * Pickup days are calendar days ("2026-12-17"), never instants: a car can be collected on a day,
 * wherever the dealer is. Everything here works on ISO date strings in the device's local
 * calendar and formats them as UTC, so no time zone can shift a day. Ported from the carrier app
 * (apps/carrier/src/lib/dates.ts), so both apps write dates the same way.
 */

const pad = (n: number) => String(n).padStart(2, '0');

export function toIsoDate(date: Date): string {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

/** Today in the dealer's own time zone, as yyyy-MM-dd. */
export function todayIso(now: Date = new Date()): string {
  return toIsoDate(now);
}

function parseIso(iso: string): number {
  const [y, m, d] = iso.split('-').map(Number);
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

export function isWeekend(iso: string): boolean {
  const day = new Date(parseIso(iso)).getUTCDay();
  return day === 0 || day === 6;
}

/*
 * Short forms for the date block and compact lines ("пт", "18", "дек"). Spelled out rather than
 * taken from Intl: short Bulgarian months differ between ICU builds ("дек", "дек." or "12").
 */
const SHORT = {
  bg: {
    weekdays: ['нд', 'пн', 'вт', 'ср', 'чт', 'пт', 'сб'],
    months: ['яну', 'фев', 'мар', 'апр', 'май', 'юни', 'юли', 'авг', 'сеп', 'окт', 'ное', 'дек'],
  },
  en: {
    weekdays: ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'],
    months: ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'],
  },
};

export interface DateParts {
  weekday: string;
  day: number;
  month: string;
}

/** The pieces of the date block on a card: weekday, day of month, month, all short. */
export function dateParts(iso: string, lang: string): DateParts {
  const date = new Date(parseIso(iso));
  const table = lang.startsWith('bg') ? SHORT.bg : SHORT.en;
  return { weekday: table.weekdays[date.getUTCDay()], day: date.getUTCDate(), month: table.months[date.getUTCMonth()] };
}

/** "пт, 18 дек" / "Fri 18 Dec". */
export function formatDayShort(iso: string, lang: string): string {
  const { weekday, day, month } = dateParts(iso, lang);
  return lang.startsWith('bg') ? `${weekday}, ${day} ${month}` : `${weekday} ${day} ${month}`;
}

/** A pickup window: "18 дек", "17–19 дек", "30 дек – 2 яну" ("17–19 Dec" in English). */
export function formatDayRange(fromIso: string, toIso: string, lang: string): string {
  const from = dateParts(fromIso, lang);
  const to = dateParts(toIso, lang);
  if (fromIso === toIso) return `${from.day} ${from.month}`;
  if (fromIso.slice(0, 7) === toIso.slice(0, 7)) return `${from.day}–${to.day} ${to.month}`;
  return `${from.day} ${from.month} – ${to.day} ${to.month}`;
}

/** The next `count` days from today: the editor's day strip. */
export function upcomingDays(today: string, count: number): string[] {
  return Array.from({ length: count }, (_, i) => addDaysIso(today, i));
}

/** Where today falls against a pickup window: what the card says after the days ("след 2 дни"). */
export type PickupTiming =
  | { kind: 'in'; days: number }
  | { kind: 'today' }
  | { kind: 'fromToday' }
  | { kind: 'left'; days: number }
  | { kind: 'lastDay' }
  | { kind: 'over' };

export function pickupTiming(from: string, to: string, today: string): PickupTiming {
  if (to < today) return { kind: 'over' };
  if (from > today) return { kind: 'in', days: daysBetween(today, from) };
  if (from === today) return to === today ? { kind: 'today' } : { kind: 'fromToday' };
  // The window opened before today: say how many pickup days are left, today included.
  return to === today ? { kind: 'lastDay' } : { kind: 'left', days: daysBetween(today, to) + 1 };
}

export interface PickupWindow {
  from: string;
  to: string;
}

/**
 * A tap on the day strip. The first tap picks one day; a later day then becomes the last pickup
 * day; an earlier day, the same day again, or any tap once a window is set starts over from
 * that day. So two taps make a window and one tap is a single day.
 */
export function pickPickupDay(window: PickupWindow, day: string): PickupWindow {
  const { from, to } = window;
  if (from && to && from === to && day > from) return { from, to: day };
  return { from: day, to: day };
}
