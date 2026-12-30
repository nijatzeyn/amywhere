"use client";

import { useLocale, useTranslations, type Locale } from "next-intl";
import { useState, type FormEvent } from "react";
import { useRouter } from "@/i18n/navigation";
import { routing } from "@/i18n/routing";
import { CITIZENSHIP_COOKIE, citizenships, type CitizenshipCode } from "@/lib/citizenship";
import { toQuery, type TripQuery } from "@/lib/search";
import styles from "./SettingsForm.module.css";
import ui from "./ui.module.css";

const languages: Record<Locale, string> = { az: "Azərbaycanca", ru: "Русский", en: "English", tr: "Türkçe" };

export function SettingsForm({ trip, initialCitizenship }: { trip: TripQuery; initialCitizenship: CitizenshipCode | null }) {
  const t = useTranslations("settings");
  const tSearch = useTranslations("search");
  const tCitizenship = useTranslations("citizenship");
  const router = useRouter();
  const currentLocale = useLocale();
  const [locale, setLocale] = useState<Locale>(currentLocale);
  const [citizenship, setCitizenship] = useState(initialCitizenship);

  function save(event: FormEvent) {
    event.preventDefault();
    if (citizenship) document.cookie = `${CITIZENSHIP_COOKIE}=${citizenship}; path=/; max-age=31536000; samesite=lax`;
    router.push({ pathname: "/", query: toQuery(trip) }, { locale });
    // The search page reads the cookie on the server, so drop any cached copy.
    router.refresh();
  }

  return (
    <form className={styles.form} onSubmit={save}>
      <fieldset className={ui.fieldset}>
        <legend className={styles.legend}>{t("language")}</legend>
        {routing.locales.map((code) => (
          <label key={code} className={styles.option} lang={code}>
            <input type="radio" name="language" checked={locale === code} onChange={() => setLocale(code)} />
            <span>{languages[code]}</span>
          </label>
        ))}
      </fieldset>
      <fieldset className={ui.fieldset}>
        <legend className={styles.legend}>{tSearch("citizenship")}</legend>
        {citizenships.map(({ code, supported }) => (
          <label key={code} className={`${styles.option} ${supported ? "" : styles.unavailable}`}>
            <input
              type="radio"
              name="citizenship"
              disabled={!supported}
              checked={citizenship === code}
              onChange={() => setCitizenship(code)}
            />
            <span>{tCitizenship(code)}</span>
            {!supported && <span className={ui.hint}>{t("soon")}</span>}
          </label>
        ))}
      </fieldset>
      <button type="submit" className={ui.button}>
        {t("save")}
      </button>
      <p className={ui.hint}>{t("hint")}</p>
    </form>
  );
}
