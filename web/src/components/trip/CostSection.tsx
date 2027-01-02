import { getLocale, getTranslations } from "next-intl/server";
import { estimateBudget, getVisa, type TripKey } from "@/lib/api";
import type { BudgetEstimate, CostComponent, MoneyRange, Visa } from "@/lib/api/types";
import { formatLong } from "@/lib/date-format";
import { tripDays } from "@/lib/dates";
import ui from "../ui.module.css";
import { Row } from "./Row";
import { SectionState } from "./SectionState";
import styles from "./trip.module.css";

/** Cost of the trip itself; the traveller's budget is compared separately, in the browser tab. */
export async function CostSection({ trip }: { trip: TripKey }) {
  const locale = await getLocale();
  let estimate: BudgetEstimate;
  let visa: Visa | null;
  try {
    [estimate, visa] = await Promise.all([
      estimateBudget({ ...trip, budget: null, mode: "wholeTrip" }),
      // Only splits the visa line in two, so the list still works without it.
      getVisa(trip.destinationId, trip.departOn, trip.citizenship, locale).then(
        (result) => result.value,
        () => null,
      ),
    ]);
  } catch (error) {
    console.error("Costs failed to load", error);
    return <SectionState failed />;
  }
  const [t, tTrip] = await Promise.all([getTranslations("costs"), getTranslations("trip")]);
  const total = estimate.total.value;
  const sources = estimate.components.flatMap((component) =>
    component.sources.map((source) => ({ ...source, kind: component.kind })),
  );
  const label = (kind: CostComponent["kind"]) => t(kind, { nights: tripDays(trip.departOn, trip.returnOn) - 1 });
  const money = ({ min, max }: MoneyRange) => (min === max ? t("amount", { amount: max }) : t("range", { min, max }));
  const certainty = ({ sourcesDiffer, sources: own }: CostComponent) =>
    sourcesDiffer
      ? tTrip("conflicting")
      : own.some((source) => source.status === "conflicting")
        ? tTrip("conflicting")
        : null;
  const isEstimate = estimate.components.some((item) => item.sources.some((source) => source.status !== "confirmed"));

  const visaRange = estimate.components.find((item) => item.kind === "visa")?.range.value;
  const visaFees =
    visa?.fee && visaRange && visa.fee.amount + (visa.serviceFee?.amount ?? 0) === visaRange.max
      ? [
          { label: t("visaFee"), amount: visa.fee.amount },
          ...(visa.serviceFee || estimate.visaServiceFeeIncluded === false
            ? [{ label: t("visaServiceFee"), amount: visa.serviceFee?.amount ?? null }]
            : []),
        ]
      : null;

  return (
    <div className={styles.card}>
      <dl className={styles.rows}>
        {estimate.components.map((component) =>
          component.kind === "visa" && visaFees ? (
            visaFees.map((fee) => (
              <Row key={fee.label} label={fee.label}>
                {fee.amount === null ? tTrip("noData") : t("amount", { amount: fee.amount })}
              </Row>
            ))
          ) : (
            <Row
              key={component.kind}
              label={label(component.kind)}
              note={component.range.value && certainty(component)}
            >
              {component.range.value
                ? money(component.range.value)
                : component.kind === "ticket"
                  ? t("noFare")
                  : tTrip("noData")}
            </Row>
          ),
        )}
        {total && (
          <Row label={t(estimate.ticketIncluded ? "total" : "totalWithoutTicket")} total>
            {money(total)}
          </Row>
        )}
      </dl>
      <p className={ui.hint}>
        {[
          t("perPerson"),
          isEstimate && t("estimates"),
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
