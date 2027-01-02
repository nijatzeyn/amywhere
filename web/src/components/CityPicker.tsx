import { useTranslations } from "next-intl";
import { Link } from "@/i18n/navigation";
import { ANYWHERE, toQuery, type TripQuery } from "@/lib/search";
import { Alert } from "./Alert";
import { CitySearch } from "./CitySearch";
import { Header } from "./Header";
import { Icon } from "./Icon";
import styles from "./CityPicker.module.css";
import ui from "./ui.module.css";

export type City = { value: string; city: string; country: string };

type Props = { kind: "from" | "to"; trip: TripQuery; search: string; cities: City[] };

export function CityPicker({ kind, trip, search, cities }: Props) {
  const t = useTranslations("picker");
  const empty = kind === "from" ? "originEmpty" : "destinationEmpty";
  return (
    <>
      <Header trip={trip} back />
      <main className={ui.page}>
        <h1 className={ui.title}>{t(`${kind}Title`)}</h1>
        <CitySearch trip={trip} pathname={`/${kind}`} initial={search} label={t("search")} />
        <h2 className={ui.label} aria-live="polite">
          {t("count", { count: cities.length })}
        </h2>
        {cities.length ? (
          <ul className={styles.list}>
            {kind === "to" && !search && (
              <li>
                <Link
                  href={{ pathname: "/", query: toQuery({ ...trip, to: ANYWHERE }) }}
                  className={styles.row}
                  aria-current={trip.to === ANYWHERE ? "true" : undefined}
                >
                  <span className={styles.city}>{t("anywhere")}</span>
                  <span className={ui.hint}>{t("anywhereHint")}</span>
                  {trip.to === ANYWHERE && <Icon name="check" />}
                </Link>
              </li>
            )}
            {cities.map(({ value, city, country }) => {
              const current = trip[kind] === value;
              return (
                <li key={value}>
                  <Link
                    href={{ pathname: "/", query: toQuery({ ...trip, [kind]: value }) }}
                    className={styles.row}
                    aria-current={current ? "true" : undefined}
                  >
                    <span className={styles.city}>{city}</span>
                    <span className={ui.hint}>{country}</span>
                    {current && <Icon name="check" />}
                  </Link>
                </li>
              );
            })}
          </ul>
        ) : (
          <Alert title={t(empty)}>{t(`${empty}Hint`)}</Alert>
        )}
      </main>
    </>
  );
}
