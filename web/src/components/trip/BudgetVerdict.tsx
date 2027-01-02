"use client";

import { useTranslations } from "next-intl";
import type { BudgetEstimate, BudgetMode, MoneyRange } from "@/lib/api/types";
import { Alert } from "../Alert";
import { Row } from "./Row";
import styles from "./trip.module.css";

const tones = { enough: "success", possible_with_savings: "warning", not_enough: "risk" } as const;

export function useMoney() {
  const t = useTranslations("costs");
  const tBudget = useTranslations("budget");
  return {
    range: ({ min, max }: MoneyRange) => (min === max ? t("amount", { amount: max }) : t("range", { min, max })),
    /** The low end is 0 when a thrifty trip already fits. */
    shortfall: ({ min, max }: MoneyRange) =>
      min > 0 ? t("range", { min, max }) : tBudget("savedUpTo", { amount: max }),
  };
}

export function BudgetVerdict({ estimate, mode }: { estimate: BudgetEstimate | null; mode: BudgetMode }) {
  const t = useTranslations("budget");
  const tCosts = useTranslations("costs");
  const money = useMoney();
  if (!estimate) return <p>{t("failed")}</p>;
  const { verdict, ticketShortfall, tripShortfall, total } = estimate;
  if (!verdict) return <Alert title={t(mode === "ticketOnly" ? "unknownFare" : "unknown")} />;
  const price =
    mode === "ticketOnly" ? estimate.components.find((item) => item.kind === "ticket")?.range.value : total.value;
  return (
    <>
      <Alert tone={tones[verdict]} title={t(verdict)}>
        {mode === "ticketOnly" ? t("ticketOnlyNote") : null}
      </Alert>
      <dl className={styles.rows}>
        {price && <Row label={mode === "ticketOnly" ? tCosts("ticket") : t("total")}>{money.range(price)}</Row>}
        {ticketShortfall && <Row label={t("ticketShort")}>{tCosts("amount", { amount: ticketShortfall.amount })}</Row>}
        {tripShortfall && (
          <Row label={t(tripShortfall.min > 0 ? "tripShort" : "tripMayBeShort")}>{money.shortfall(tripShortfall)}</Row>
        )}
      </dl>
    </>
  );
}
