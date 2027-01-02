import { getLocale, getTranslations } from "next-intl/server";
import { estimateBudget, type TripKey } from "@/lib/api";
import type { BudgetEstimate, CostComponent, MoneyRange } from "@/lib/api/types";
import { formatLong } from "@/lib/date-format";
import { tripDays } from "@/lib/dates";
import ui from "../ui.module.css";
import { Row } from "./Row";
import { SectionState } from "./SectionState";
import styles from "./trip.module.css";

/** Cost of the trip itself; the traveller's budget is compared separately, in the browser tab. */
export async function CostSection({ trip }: { trip: TripKey }) {
  let estimate: BudgetEstimate;
  try {
    estimate = await estimateBudget({ ...trip, budget: null, mode: "wholeTrip" });
  } catch (error) {
    console.error("Costs failed to load", error);
    return <SectionState failed />;
  }
  const [t, tTrip, locale] = await Promise.all([getTranslations("costs"), getTranslations("trip"), getLocale()]);
  const total = estimate.total.value;
  const sources = estimate.components.flatMap((component) =>
    component.sources.map((source) => ({ ...source, kind: component.kind })),
  );
  const label = (kind: CostComponent["kind"]) => t(kind, { nights: tripDays(trip.departOn, trip.returnOn) - 1 });
  const money = ({ min, max }: MoneyRange) => (min === max ? t("amount", { amount: max }) : t("range", { min, max }));
  const certainty = ({ sourcesDiffer, sources: own }: CostComponent) =>
    sourcesDiffer ? tTrip("conflicting") : own.some((source) => source.status !== "confirmed") ? t("estimate") : null;

  return (
    <div className={styles.card}>
      <dl className={styles.rows}>
        {estimate.components.map((component) => (
          <Row key={component.kind} label={label(component.kind)} note={component.range.value && certainty(component)}>
            {component.range.value
              ? money(component.range.value)
              : component.kind === "ticket"
                ? t("noFare")
                : tTrip("noData")}
          </Row>
        ))}
        {total && (
          <Row label={t(estimate.ticketIncluded ? "total" : "totalWithoutTicket")} total>
            {money(total)}
          </Row>
        )}
      </dl>
      <p className={ui.hint}>
        {[
          t("perPerson"),
          !total && t("noTotal"),
          total && !estimate.visaCostIncluded && t("visaExcluded"),
          total && estimate.visaServiceFeeIncluded === false && t("visaServiceFeeExcluded"),
          total && estimate.insuranceCostIncluded === false && t("insuranceExcluded"),
          total &&
            estimate.components.some((item) => item.kind === "localFees" && !item.range.value) &&
            t("localFeesExcluded"),
        ]
          .filter(Boolean)
          .join(" ")}
      </p>
      {sources.length > 0 && (
        <details>
          <summary>{t("sources")}</summary>
          <ul className={styles.list}>
            {sources.map((source) => (
              <li key={`${source.kind} ${source.url}`}>
                <a href={source.url} target="_blank" rel="noopener">
                  {label(source.kind)}
                </a>{" "}
                <span className={ui.hint}>{tTrip("checked", { date: formatLong(source.checkedAt, locale) })}</span>
              </li>
            ))}
          </ul>
        </details>
      )}
    </div>
  );
}
