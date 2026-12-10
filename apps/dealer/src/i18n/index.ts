import i18n from 'i18next';
import { initReactI18next } from 'react-i18next';
import { bg } from './bg';
import { en } from './en';

const savedLang = localStorage.getItem('app-language') || 'bg';

i18n.use(initReactI18next).init({
  resources: {
    bg: { translation: bg },
    en: { translation: en },
  },
  lng: savedLang,
  fallbackLng: 'bg',
  interpolation: { escapeValue: false },
});

export default i18n;