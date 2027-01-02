"use client";

import { useTranslations } from "next-intl";
import { useEffect, useState } from "react";
import { Link } from "@/i18n/navigation";
import type { TripKey } from "@/lib/api";
import type { BudgetMode } from "@/lib/api/types";
import { useBudgetDraft } from "@/lib/budget-draft";
import { parseBudget, toQuery, type TripQuery } from "@/lib/search";
import ui from "../ui.module.css";
import { checkBudget, type BudgetAnswer } from "./budget-action";
import { Row } from "./Row";
import styles from "./trip.module.css";

type Props = { trip: Omit<TripKey, "citizenship">; query: TripQuery };

/** Runs in the browser because the budget is stored only in this tab. */
export function BudgetCheck({ trip, query }: Props) {
  const t = useTranslations("budget");
  const tTrip = useTranslations("trip");
  const draft = useBudgetDraft();
  const parsed = parseBudget(draft.amount);
  const amount = parsed.ok ? parsed.amount : null;
  const { mode } = draft;
  const { destinationId, origin, departOn, returnOn } = trip;
  const [answer, setAnswer] = useState<BudgetAnswer | null | undefined>(undefined);

  useEffect(() => {
    if (!amount) return;
    let current = true;
    checkBudget({ destinationId, origin, departOn, returnOn, amount, mode })
      .catch(() => null)
      .then((result) => current && setAnswer(result));
    return () => {
      current = false;
    };
  }, [destinationId, origin, departOn, returnOn, amount, mode]);

  return (
    <section className={styles.card} aria-labelledby="budget-title">
      <h2 id="budget-title" className={ui.hint}>
        {t("title")}
      </h2>
      {amount ? (
        <>
          <p>{t(mode === "ticketOnly" ? "forTicket" : "forTrip", { amount })}</p>
          <div role="status" className={styles.rows}>
            {answer === undefined ? <p className={ui.hint}>{tTrip("loading")}</p> : <Answer answer={answer} mode={mode} />}
          </div>
        </>
      ) : (
        <p>{t("ask")}</p>
      )}
      <Link href={{ pathname: "/", query: toQuery(query) }} className={`${ui.button} ${ui.secondary}`}>
        {t(amount ? "change" : "enter")}
      </Link>
    </section>
  );
}

function Answer({ answer, mode }: { answer: BudgetAnswer | null; mode: BudgetMode }) {
  const t = useTranslations("budget");
  const tCosts = useTranslations("costs");
  if (!answer) return <p>{t("failed")}</p>;
  const { verdict, ticketShortfall, tripShortfall } = answer;
  if (!verdict) return <p>{t(mode === "ticketOnly" ? "unknownFare" : "unknown")}</p>;
  return (
    <>
      <strong className={styles.title}>{t(verdict)}</strong>
      {(ticketShortfall || tripShortfall) && (
        <dl className={styles.rows}>
          {ticketShortfall && (
            <Row label={t("ticketShort")}>{tCosts("amount", { amount: ticketShortfall.amount })}</Row>
          )}
          {tripShortfall && (
            <Row label={t("tripShort")}>
              {tripShortfall.min > 0
                ? tCosts("range", { min: tripShortfall.min, max: tripShortfall.max })
                : t("upTo", { amount: tripShortfall.max })}
            </Row>
          )}
        </dl>
      )}
    </>
  );
}
