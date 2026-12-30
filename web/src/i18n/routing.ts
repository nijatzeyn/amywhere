import { defineRouting } from "next-intl/routing";

const YEAR = 60 * 60 * 24 * 365;

export const routing = defineRouting({
  locales: ["az", "ru", "en", "tr"],
  defaultLocale: "az",
  localeCookie: { maxAge: YEAR },
});
