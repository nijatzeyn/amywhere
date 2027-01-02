"use client";

import { useTranslations } from "next-intl";
import { useEffect, useState } from "react";
import { Link } from "@/i18n/navigation";
import type { Destination, Surprise } from "@/lib/api/types";
import { useBudgetDraft } from "@/lib/budget-draft";
import { parseBudget, toQuery, type TripQuery } from "@/lib/search";
import ui from "../ui.module.css";
import { searchSurprise } from "./budget-action";
import { SectionState } from "./SectionState";
import { TripCard } from "./TripCard";
import type { Place } from "./use-budget";
import styles from "./trip.module.css";

type Props = { place: Omit<Place, "destinationId">; query: TripQuery; destinations: Destination[] };

/** Runs in the browser because the budget is stored only in this tab. */
export function SurpriseResults({ place: { origin, departOn, returnOn }, query, destinations }: Props) {
  const t = useTranslations("surprise");
  const tBudget = useTranslations("budget");
  const parsed = parseBudget(useBudgetDraft().amount);
  const amount = parsed.ok ? parsed.amount : null;
  const [result, setResult] = useState<Surprise | null | undefined>(undefined);

  useEffect(() => {
    if (!amount) return;
    let current = true;
    searchSurprise({ origin, departOn, returnOn, amount })
      .catch(() => null)
      .then((found) => current && setResult(found));
    return () => {
      current = false;
    };
  }, [origin, departOn, returnOn, amount]);

  const change = (
    <Link href={{ pathname: "/", query: toQuery(query) }} className={`${ui.button} ${ui.secondary}`}>
      {amount ? t("change") : tBudget("enter")}
    </Link>
  );
  if (!amount) return change;
  if (result === undefined) return <SectionState />;
  if (result === null) return <SectionState failed />;
  const { results, suggestionsType, pricesMissing } = result;
  const fits = suggestionsType === null && results.length > 0;
  return (
    <>
      <div role="status" className={ui.stack}>
        {fits ? (
          <h2 className={styles.title}>{t("found", { amount, count: results.length })}</h2>
        ) : (
          // Missing prices prove nothing, so "no trips" would be wrong.
          !(pricesMissing && !results.length) && <h2 className={styles.title}>{t("notFound", { amount })}</h2>
        )}
        {pricesMissing && <p>{t("pricesMissing")}</p>}
      </div>
      {results.length > 0 && (
        <section className={styles.section} aria-label={suggestionsType ? tBudget(suggestionsType) : undefined}>
          {suggestionsType === "cheapestOverBudget" && <p>{tBudget("overBudgetHint")}</p>}
          <ul className={styles.grid}>
            {results.map(({ reason, ...trip }) => (
              <TripCard
                key={trip.destinationId}
                {...trip}
                origin={origin}
                destination={destinations.find((item) => item.id === trip.destinationId)}
              >
                <p>
                  <strong>{t("why")}</strong> {reason.kind === "event" ? t("event", { name: reason.text }) : t("price")}
                </p>
              </TripCard>
            ))}
          </ul>
          <p className={ui.hint}>{tBudget("offersNote")}</p>
        </section>
      )}
      {change}
    </>
  );
}
