"use client";

import { useTranslations } from "next-intl";
import type { ReactNode } from "react";
import { Link } from "@/i18n/navigation";
import type { Destination, Fare, MoneyRange, Verdict, VisaRequirement, WarningLevel } from "@/lib/api/types";
import { landscapeStyle } from "@/lib/landscape";
import ui from "../ui.module.css";
import { useMoney } from "./BudgetVerdict";
import { CostNotes } from "./CostNotes";
import { Row } from "./Row";
import styles from "./trip.module.css";

type Props = {
  destination: Destination | undefined;
  origin: string;
  fare: Fare;
  total: MoneyRange | null;
  visa: { requirement: VisaRequirement; warningLevel: WarningLevel } | null;
  visaCostIncluded: boolean;
  visaServiceFeeIncluded: boolean | null;
  insuranceCostIncluded: boolean | null;
  localFeesIncluded?: boolean | null;
  verdict?: Verdict;
  shortfall?: MoneyRange | null;
  ticketOnly?: boolean;
  children?: ReactNode;
};

/** A destination in any list of trips. */
export function TripCard({
  destination,
  origin,
  fare,
  total,
  visa,
  verdict,
  shortfall,
  ticketOnly,
  children,
  ...notes
}: Props) {
  const t = useTranslations("budget");
  const tVisa = useTranslations("visa");
  const tFare = useTranslations("fare");
  const tCosts = useTranslations("costs");
  const tAnywhere = useTranslations("anywhere");
  const tTrip = useTranslations("trip");
  const money = useMoney();
  if (!destination) return null;
  const name = `${destination.city}, ${destination.country}`;
  return (
    <li className={styles.card}>
      <span className={styles.picture} style={landscapeStyle(destination.id)} />
      <h3>{name}</h3>
      {verdict && <p className={styles[verdict]}>{t(verdict)}</p>}
      <dl className={styles.rows}>
        <Row label={tCosts("ticket")}>{tFare("price", { amount: fare.price.amount })}</Row>
        {!ticketOnly && <Row label={t("total")}>{total ? money.range(total) : tTrip("noData")}</Row>}
        {shortfall && <Row label={t("short")}>{money.shortfall(shortfall)}</Row>}
        <Row label={tFare("outbound")}>{tFare("transfers", { count: fare.outboundTransfers })}</Row>
        <Row label={tFare("return")}>{tFare("transfers", { count: fare.returnTransfers })}</Row>
        {visa !== null && (
          <Row label={tVisa("title")} note={visa.warningLevel === "yellow" ? tVisa("tight") : null}>
            {tVisa(visa.requirement)}
          </Row>
        )}
        {visa === null && <Row label={tVisa("title")}>{tAnywhere("visaUnknown")}</Row>}
      </dl>
      {children}
      {!ticketOnly && total && <CostNotes {...notes} />}
      <Link
        href={{
          pathname: `/trip/${destination.id}`,
          query: { from: origin, depart: fare.departOn, return: fare.returnOn },
        }}
        className={`${ui.button} ${ui.secondary}`}
        aria-label={`${t("view")}: ${name}`}
      >
        {t("view")}
      </Link>
    </li>
  );
}
