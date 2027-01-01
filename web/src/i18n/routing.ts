import { defineRouting } from "next-intl/routing";

const YEAR = 60 * 60 * 24 * 365;

export const routing = defineRouting({
  locales: ["az", "ru", "en", "tr"],
  defaultLocale: "az",
  localeCookie: { maxAge: YEAR },
});

/** Each language is always shown in its own name. */
export const languageNames: Record<(typeof routing.locales)[number], string> = {
  az: "Azərbaycanca",
  ru: "Русский",
  en: "English",
  tr: "Türkçe",
};
