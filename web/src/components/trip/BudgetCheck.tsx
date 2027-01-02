"use client";

import { useTranslations } from "next-intl";
import { Link } from "@/i18n/navigation";
import { toQuery, type TripQuery } from "@/lib/search";
import ui from "../ui.module.css";
import { BudgetVerdict } from "./BudgetVerdict";
import { useBudget, type Place } from "./use-budget";
import styles from "./trip.module.css";

/** Runs in the browser because the budget is stored only in this tab. */
export function BudgetCheck({ trip, query }: { trip: Place; query: TripQuery }) {
  const t = useTranslations("budget");
  const tTrip = useTranslations("trip");
  const { amount, mode, estimate } = useBudget(trip);
  const hasOffers = Boolean(estimate?.savings.length || estimate?.suggestions.length);

  return (
    <section className={styles.card} aria-labelledby="budget-title">
      <h2 id="budget-title" className={ui.hint}>
        {t("title")}
      </h2>
      {amount ? (
        <>
          <p>{t(mode === "ticketOnly" ? "forTicket" : "forTrip", { amount })}</p>
          <div role="status" className={styles.rows}>
            {estimate === undefined ? (
              <p className={ui.hint}>{tTrip("loading")}</p>
            ) : (
              <BudgetVerdict estimate={estimate} mode={mode} />
            )}
          </div>
        </>
      ) : (
        <p>{t("ask")}</p>
      )}
      {amount && hasOffers && (
        <Link
          href={{ pathname: `/trip/${trip.destinationId}/budget`, query: toQuery({ ...query, to: null }) }}
          className={`${ui.button} ${ui.secondary}`}
        >
          {t("offers")}
        </Link>
      )}
      <Link href={{ pathname: "/", query: toQuery(query) }} className={`${ui.button} ${ui.secondary}`}>
        {t(amount ? "change" : "enter")}
      </Link>
    </section>
  );
}
