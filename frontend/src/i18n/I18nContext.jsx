import React, { createContext, useContext, useState } from 'react';
import en from './en.json';
import ta from './ta.json';

const MESSAGES = { en, ta };
const I18nContext = createContext(null);

export function I18nProvider({ children }) {
  const [lang, setLang] = useState(() => localStorage.getItem('canteen_lang') || 'en');

  const toggleLang = () => {
    const next = lang === 'en' ? 'ta' : 'en';
    setLang(next);
    localStorage.setItem('canteen_lang', next);
  };

  const t = (key, vars) => {
    let text = MESSAGES[lang]?.[key] ?? MESSAGES.en[key] ?? key;
    if (vars) {
      Object.entries(vars).forEach(([k, v]) => {
        text = text.replace(`{${k}}`, String(v));
      });
    }
    return text;
  };

  return (
    <I18nContext.Provider value={{ lang, toggleLang, t }}>
      {children}
    </I18nContext.Provider>
  );
}

export function useI18n() {
  return useContext(I18nContext);
}
