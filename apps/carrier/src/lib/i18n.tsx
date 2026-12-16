import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import { bg, en, type Messages } from "./messages";

export type Language = "bg" | "en";

const STORAGE_KEY = "tovar-language";
const DICTIONARIES: Record<Language, Messages> = { bg, en };
/** BCP 47 tags for dates and prices: Bulgarian, and British English for day-month order. */
const LOCALES: Record<Language, string> = { bg: "bg-BG", en: "en-GB" };

function readStoredLanguage(): Language {
  try {
    return localStorage.getItem(STORAGE_KEY) === "en" ? "en" : "bg";
  } catch {
    return "bg";
  }
}

interface I18nValue {
  lang: Language;
  locale: string;
  t: Messages;
  setLang: (lang: Language) => void;
}

const I18nContext = createContext<I18nValue | null>(null);

/** Bulgarian by default; a choice made on the profile or sign-in screen is kept on the device. */
export function LanguageProvider({ children, initial }: { children: ReactNode; initial?: Language }) {
  const [lang, setLangState] = useState<Language>(() => initial ?? readStoredLanguage());

  useEffect(() => {
    document.documentElement.lang = lang;
  }, [lang]);

  const setLang = useCallback((next: Language) => {
    setLangState(next);
    try {
      localStorage.setItem(STORAGE_KEY, next);
    } catch {
      // Private mode: the choice lasts for this visit only.
    }
  }, []);

  const value = useMemo(() => ({ lang, locale: LOCALES[lang], t: DICTIONARIES[lang], setLang }), [lang, setLang]);

  return <I18nContext.Provider value={value}>{children}</I18nContext.Provider>;
}

export function useI18n(): I18nValue {
  const value = useContext(I18nContext);
  if (!value) throw new Error("useI18n must be used inside LanguageProvider");
  return value;
}
