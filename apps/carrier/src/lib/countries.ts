import type { Language } from "./i18n";

/**
 * The countries a trip stop may be in. Must equal the API's SupportedCountries
 * (services/api/.../domain/model/transport/SupportedCountries.java): EU-27, EEA/EFTA + UK, and
 * the Western Balkans. The API rejects any other code.
 */
export const SUPPORTED_COUNTRIES = [
  "AT", "BE", "BG", "HR", "CY", "CZ", "DK", "EE", "FI", "FR", "DE", "GR", "HU", "IE",
  "IT", "LV", "LT", "LU", "MT", "NL", "PL", "PT", "RO", "SK", "SI", "ES", "SE",
  "NO", "CH", "IS", "LI", "GB",
  "RS", "MK", "BA", "ME", "AL",
] as const;

export type CountryCode = (typeof SUPPORTED_COUNTRIES)[number];

/** Where Bulgarian car transporters run most often: listed first so they are one tap away. */
export const FREQUENT_COUNTRIES: readonly CountryCode[] = ["BG", "DE", "AT", "IT", "NL", "BE", "FR"];

export function isSupportedCountry(code: string): code is CountryCode {
  return (SUPPORTED_COUNTRIES as readonly string[]).includes(code);
}

const displayNames = new Map<Language, Intl.DisplayNames | null>();

export function countryName(code: string, lang: Language): string {
  if (!displayNames.has(lang)) {
    try {
      displayNames.set(lang, new Intl.DisplayNames([lang], { type: "region" }));
    } catch {
      displayNames.set(lang, null);
    }
  }
  return displayNames.get(lang)?.of(code) ?? code;
}

export interface CountryOption {
  code: CountryCode;
  name: string;
}

/** The frequent group, then every country alphabetically in the current language. */
export function countryOptions(lang: Language): { frequent: CountryOption[]; all: CountryOption[] } {
  const option = (code: CountryCode) => ({ code, name: countryName(code, lang) });
  const collator = new Intl.Collator(lang);
  return {
    frequent: FREQUENT_COUNTRIES.map(option),
    all: SUPPORTED_COUNTRIES.map(option).sort((a, b) => collator.compare(a.name, b.name)),
  };
}

/**
 * A few big pickup and drop-off cities per frequent country, offered as typing suggestions next to
 * the cities the carrier has used before. Only a convenience: any city can be typed.
 */
const CITY_SEEDS: Partial<Record<CountryCode, Record<Language, string[]>>> = {
  BG: {
    bg: ["София", "Пловдив", "Варна", "Бургас", "Русе", "Стара Загора"],
    en: ["Sofia", "Plovdiv", "Varna", "Burgas", "Ruse", "Stara Zagora"],
  },
  DE: {
    bg: ["Мюнхен", "Берлин", "Хамбург", "Франкфурт", "Щутгарт", "Кьолн"],
    en: ["Munich", "Berlin", "Hamburg", "Frankfurt", "Stuttgart", "Cologne"],
  },
  AT: { bg: ["Виена", "Грац", "Линц", "Залцбург"], en: ["Vienna", "Graz", "Linz", "Salzburg"] },
  IT: { bg: ["Милано", "Торино", "Верона", "Болоня", "Рим"], en: ["Milan", "Turin", "Verona", "Bologna", "Rome"] },
  NL: { bg: ["Амстердам", "Ротердам", "Утрехт", "Айндховен"], en: ["Amsterdam", "Rotterdam", "Utrecht", "Eindhoven"] },
  BE: { bg: ["Брюксел", "Антверпен", "Гент", "Лиеж"], en: ["Brussels", "Antwerp", "Ghent", "Liège"] },
  FR: { bg: ["Париж", "Лион", "Страсбург", "Марсилия"], en: ["Paris", "Lyon", "Strasbourg", "Marseille"] },
};

/** The carrier's own earlier cities for this country first, then the seed list, without repeats. */
export function citySuggestions(code: string, lang: Language, used: readonly string[] = []): string[] {
  const seen = new Set<string>();
  const result: string[] = [];
  const seed = isSupportedCountry(code) ? (CITY_SEEDS[code]?.[lang] ?? []) : [];
  for (const city of [...used, ...seed]) {
    const key = city.trim().toLocaleLowerCase(lang);
    if (key && !seen.has(key)) {
      seen.add(key);
      result.push(city.trim());
    }
  }
  return result;
}
