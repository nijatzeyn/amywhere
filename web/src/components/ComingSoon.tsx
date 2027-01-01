import { useLocale, useTranslations } from "next-intl";
import { Link } from "@/i18n/navigation";
import { languageNames, routing } from "@/i18n/routing";
import { brand } from "@/lib/brand";
import styles from "./ComingSoon.module.css";

/** Shown at `/{locale}` while COMING_SOON=1; proxy.ts sends every other path here. */
export function ComingSoon() {
  const locale = useLocale();
  const t = useTranslations("soon");
  return (
    <div className={styles.page}>
      {/* Plain text until the logo is approved. */}
      <header className={styles.brand}>{brand.name}</header>
      <main className={styles.main}>
        <p className={styles.badge}>{t("title")}</p>
        <h1 lang="en">{brand.slogan}</h1>
        <p className={styles.text}>{t("text")}</p>
      </main>
      <nav aria-label={t("languages")}>
        <ul className={styles.languages}>
          {routing.locales.map((code) => (
            <li key={code}>
              <Link href="/" locale={code} lang={code} aria-current={code === locale ? "true" : undefined}>
                {languageNames[code]}
              </Link>
            </li>
          ))}
        </ul>
      </nav>
    </div>
  );
}
