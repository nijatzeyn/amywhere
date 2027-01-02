"use client";

import { useTranslations } from "next-intl";
import { useState } from "react";
import { Link } from "@/i18n/navigation";
import type { Anywhere, AnywhereItem, Destination, MoneyRange } from "@/lib/api/types";
import picker from "../CityPicker.module.css";
import ui from "../ui.module.css";
import { TripCard } from "./TripCard";
import type { Place } from "./use-budget";
import styles from "./trip.module.css";

type Filter = "popular" | "visaFree" | "direct";
type Props = {
  result: Anywhere;
  place: Omit<Place, "destinationId">;
  destinations: Destination[];
  hasCitizenship: boolean;
};

/** The total is given for the cheapest ticket, so a dearer direct one adds the difference. */
function withFare(item: AnywhereItem, direct: boolean) {
  const cheapest = item.fare.value;
  const fare = direct ? item.directFare : cheapest;
  const extra = fare && cheapest ? fare.price.amount - cheapest.price.amount : 0;
  const total: MoneyRange | null = item.total.value && {
    ...item.total.value,
    min: item.total.value.min + extra,
    max: item.total.value.max + extra,
  };
  return { ...item, fare, total, visa: item.visa.value };
}

export function AnywhereList({ result, place, destinations, hasCitizenship }: Props) {
  const t = useTranslations("anywhere");
  const [active, setActive] = useState<Filter[]>([]);
  const has = (filter: Filter) => active.includes(filter);
  const filters: Filter[] = [
    ...(result.popularitySource ? (["popular"] as const) : []),
    ...(hasCitizenship ? (["visaFree"] as const) : []),
    "direct",
  ];
  const items = result.items
    .filter((item) => !has("popular") || item.isPopular)
    .filter((item) => !has("visaFree") || item.visa.value?.requirement === "none")
    .filter((item) => !has("direct") || item.directFare)
    .map((item) => withFare(item, has("direct")));
  const priced = items
    .flatMap(({ fare, ...item }) => (fare ? [{ ...item, fare }] : []))
    .sort((a, b) => a.fare.price.amount - b.fare.price.amount);
  const inTime = priced.filter((item) => item.visa?.warningLevel !== "red");
  const late = priced.filter((item) => item.visa?.warningLevel === "red");
  const unpriced = items.filter((item) => !item.fare);
  const find = (id: string) => destinations.find((item) => item.id === id);

  const cards = (list: typeof priced) => (
    <ul className={styles.grid}>
      {list.map((item) => (
        <TripCard key={item.destinationId} {...item} origin={place.origin} destination={find(item.destinationId)} />
      ))}
    </ul>
  );

  return (
    <>
      <div role="group" aria-label={t("filters")} className={styles.filters}>
        {filters.map((filter) => (
          <button
            key={filter}
            type="button"
            aria-pressed={has(filter)}
            onClick={() => setActive(has(filter) ? active.filter((item) => item !== filter) : [...active, filter])}
          >
            {t(filter)}
          </button>
        ))}
      </div>
      <div role="status">
        {items.length ? (
          <strong>{t("count", { count: priced.length, total: items.length })}</strong>
        ) : (
          <p>{t("empty")}</p>
        )}
      </div>
      {!items.length && (
        <button type="button" className={`${ui.button} ${ui.secondary}`} onClick={() => setActive([])}>
          {t("clear")}
        </button>
      )}
      {priced.length > 0 && <p className={ui.hint}>{t("order")}</p>}
      {inTime.length > 0 && cards(inTime)}
      {late.length > 0 && (
        <section className={styles.section} aria-labelledby="late-title">
          <h2 id="late-title" className={styles.title}>
            {t("late")}
          </h2>
          <p>{t("lateHint")}</p>
          {cards(late)}
        </section>
      )}
      {unpriced.length > 0 && (
        <section className={styles.section} aria-labelledby="unpriced-title">
          <h2 id="unpriced-title" className={styles.title}>
            {t("noFare")}
          </h2>
          <ul className={picker.list}>
            {unpriced.map(({ destinationId }) => (
              <li key={destinationId}>
                <Link
                  href={{
                    pathname: `/trip/${destinationId}`,
                    query: { from: place.origin, depart: place.departOn, return: place.returnOn },
                  }}
                  className={picker.row}
                >
                  <span className={picker.city}>{find(destinationId)?.city}</span>
                  <span className={ui.hint}>{t("nearby")}</span>
                </Link>
              </li>
            ))}
          </ul>
        </section>
      )}
      {result.popularitySource && (
        <p className={ui.hint}>
          <a href={result.popularitySource.url} target="_blank" rel="noopener">
            {t("popularSource", { name: result.popularitySource.name })}
          </a>
        </p>
      )}
    </>
  );
}
