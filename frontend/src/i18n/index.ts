import i18n from 'i18next';
import { initReactI18next } from 'react-i18next';
import { en } from './en';
import { hu } from './hu';
import { ro } from './ro';
import { uk } from './uk';

export const CHEIE_LIMBA = 'resq_limba';

export type CodLimba = 'ro' | 'en' | 'ua' | 'hu';

export const LIMBI_DISPONIBILE: { cod: CodLimba; eticheta: string; numeNativ: string; htmlLang: string }[] = [
  { cod: 'ro', eticheta: 'RO', numeNativ: 'Română', htmlLang: 'ro' },
  { cod: 'en', eticheta: 'EN', numeNativ: 'English', htmlLang: 'en' },
  { cod: 'ua', eticheta: 'UA', numeNativ: 'Українська', htmlLang: 'uk' },
  { cod: 'hu', eticheta: 'HU', numeNativ: 'Magyar', htmlLang: 'hu' },
];

function citesteLimbaInitiala(): CodLimba {
  try {
    const salvata = localStorage.getItem(CHEIE_LIMBA);
    if (salvata === 'ro' || salvata === 'en' || salvata === 'ua' || salvata === 'hu') {
      return salvata;
    }
    const browser = (navigator.language || '').toLowerCase();
    if (browser.startsWith('uk')) return 'ua';
    if (browser.startsWith('hu')) return 'hu';
    if (browser.startsWith('en')) return 'en';
  } catch {
    // Mediu Node / teste Vitest
  }
  return 'ro';
}

export function schimbaLimba(cod: CodLimba): void {
  void i18n.changeLanguage(cod);
  try {
    localStorage.setItem(CHEIE_LIMBA, cod);
    const meta = LIMBI_DISPONIBILE.find((l) => l.cod === cod);
    if (typeof document !== 'undefined' && meta) {
      document.documentElement.lang = meta.htmlLang;
    }
  } catch {
    // Mediu fără DOM
  }
}

void i18n.use(initReactI18next).init({
  resources: {
    ro: { translation: ro },
    en: { translation: en },
    ua: { translation: uk },
    hu: { translation: hu },
  },
  lng: citesteLimbaInitiala(),
  fallbackLng: 'ro',
  interpolation: {
    escapeValue: false,
  },
});

export default i18n;
