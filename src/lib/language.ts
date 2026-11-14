import type { i18n as I18n } from 'i18next';

/** The app has two languages, so switching always means "the other one"; the choice is remembered. */
export const toggleLanguage = (i18n: I18n) => {
  const next = i18n.language === 'bg' ? 'en' : 'bg';
  i18n.changeLanguage(next);
  localStorage.setItem('app-language', next);
};

/** The other language, named in itself, which is what a switch should say. */
export const otherLanguageName = (i18n: I18n) => (i18n.language === 'bg' ? 'English' : 'Български');
