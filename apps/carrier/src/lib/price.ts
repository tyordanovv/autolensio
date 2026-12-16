/**
 * Price per car, in euro. Typed by hand on a phone keyboard, so the parser is forgiving about the
 * things people actually type ("450", "450,50", "1 200", "€ 450") and strict about everything
 * else: an ambiguous "1.200" is rejected rather than guessed. The API column is NUMERIC(10,2).
 */

export type PriceParse = { ok: true; value: number | null } | { ok: false };

export function parsePrice(text: string): PriceParse {
  const cleaned = text
    .replace(/[\s\u00a0\u202f]/g, "")
    .replace(/€|eur(o)?|евро/gi, "");
  if (cleaned === "") return { ok: true, value: null };
  if (!/^\d{1,6}([.,]\d{1,2})?$/.test(cleaned)) return { ok: false };
  return { ok: true, value: Number(cleaned.replace(",", ".")) };
}

/** The editor's text for a stored price: "450" or "450,50" in Bulgarian, "450.50" in English. */
export function priceToInput(value: number | null, locale: string): string {
  if (value === null) return "";
  if (Number.isInteger(value)) return String(value);
  const text = value.toFixed(2);
  return locale.startsWith("bg") ? text.replace(".", ",") : text;
}

const formatters = new Map<string, Intl.NumberFormat>();

/** "450 €" / "€450", with cents only when there are any. */
export function formatPrice(value: number, locale: string): string {
  const cents = !Number.isInteger(value);
  const key = `${locale}|${cents}`;
  let formatter = formatters.get(key);
  if (!formatter) {
    formatter = new Intl.NumberFormat(locale, {
      style: "currency",
      currency: "EUR",
      minimumFractionDigits: cents ? 2 : 0,
      maximumFractionDigits: 2,
    });
    formatters.set(key, formatter);
  }
  return formatter.format(value);
}
