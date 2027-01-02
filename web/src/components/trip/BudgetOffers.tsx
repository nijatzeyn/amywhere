"use client";

import { useLocale, useTranslations } from "next-intl";
import { Link } from "@/i18n/navigation";
import type { Destination, MoneyRange, Saving, Suggestion } from "@/lib/api/types";
import { formatRange } from "@/lib/date-format";
import { addDays, tripDays } from "@/lib/dates";
import { toQuery, type TripQuery } from "@/lib/search";
import ui from "../ui.module.css";
import { BudgetVerdict, useMoney } from "./BudgetVerdict";
import { Row } from "./Row";
import { SectionState } from "./SectionState";
import { useBudget, type Place } from "./use-budget";
import styles from "./trip.module.css";

type Props = { trip: Place; query: TripQuery; destinations: Destination[] };

/** Budget result with cheaper versions of the same trip and other destinations. */
export function BudgetOffers({ trip, query, destinations }: Props) {
  const t = useTranslations("budget");
  const { amount, mode, estimate } = useBudget(trip);
  const change = (
    <Link href={{ pathname: "/", query: toQuery(query) }} className={`${ui.button} ${ui.secondary}`}>
      {t(amount ? "change" : "enter")}
    </Link>
  );
  if (!amount) {
    return (
      <>
        <p>{t("ask")}</p>
        {change}
      </>
    );
  }
  if (estimate === undefined) return <SectionState />;
  const savings = estimate?.savings ?? [];
  const suggestions = estimate?.suggestions ?? [];
  const short = estimate?.verdict && estimate.verdict !== "enough";
  return (
    <>
      <p>{t(mode === "ticketOnly" ? "forTicket" : "forTrip", { amount })}</p>
      <div className={styles.card} role="status">
        <BudgetVerdict estimate={estimate} mode={mode} />
      </div>
      {change}
      {short && !savings.length && !suggestions.length && <p>{t("noOffers")}</p>}
      {savings.length > 0 && (
        <section className={styles.section} aria-labelledby="savings-title">
          <h2 id="savings-title" className={styles.title}>
            {t("cheaper")}
          </h2>
          <ul className={styles.grid}>
            {savings.map((saving) => (
              <SavingCard key={JSON.stringify(saving.changes)} saving={saving} trip={trip} budget={amount} />
            ))}
          </ul>
        </section>
      )}
      {suggestions.length > 0 && estimate?.suggestionsType && (
        <section className={styles.section} aria-labelledby="suggestions-title">
          <h2 id="suggestions-title" className={styles.title}>
            {t(estimate.suggestionsType)}
          </h2>
          {estimate.suggestionsType === "cheapestOverBudget" && <p>{t("overBudgetHint")}</p>}
          <ul className={styles.grid}>
            {suggestions.map((suggestion) => (
              <SuggestionCard
                key={suggestion.destinationId}
                suggestion={suggestion}
                origin={trip.origin}
                destination={destinations.find((item) => item.id === suggestion.destinationId)}
                ticketOnly={mode === "ticketOnly"}
              />
            ))}
          </ul>
        </section>
      )}
      {(savings.length > 0 || suggestions.length > 0) && <p className={ui.hint}>{t("offersNote")}</p>}
    </>
  );
}

function newDates(trip: Place, { changes }: Saving) {
  const dates = changes.find((change) => change.kind === "otherDates");
  if (dates) return { departOn: dates.departOn, returnOn: dates.returnOn };
  const shorter = changes.find((change) => change.kind === "fewerNights");
  return shorter ? { departOn: trip.departOn, returnOn: addDays(trip.departOn, shorter.nights) } : null;
}

function SavingCard({ saving, trip, budget }: { saving: Saving; trip: Place; budget: number }) {
  const t = useTranslations("budget");
  const tCosts = useTranslations("costs");
  const money = useMoney();
  const tIdeas = useTranslations("ideas");
  const locale = useLocale();
  const dates = newDates(trip, saving);
  const nights = tripDays(trip.departOn, trip.returnOn) - 1;
  const cheaperStay = saving.changes.some((change) => change.kind === "cheaperStay");
  // The next page prices an average stay, so it applies only the new dates.
  const action = t(cheaperStay ? "openDates" : "apply");
  const title = saving.changes
    .map((change) =>
      change.kind === "fewerNights" ? t("fewerNights", { count: nights - change.nights }) : t(change.kind),
    )
    .join(" + ");
  const fits = (total: MoneyRange) =>
    budget >= total.max ? t("enough") : budget >= total.min ? t("possible_with_savings") : t("stillShort");
  return (
    <li className={styles.card}>
      <h3>{title}</h3>
      {dates && (
        <p>
          {tIdeas("dates", {
            range: formatRange(dates.departOn, dates.returnOn, locale),
            days: tripDays(dates.departOn, dates.returnOn),
          })}
        </p>
      )}
      {cheaperStay && <p>{t("stayHint")}</p>}
      <dl className={styles.rows}>
        <Row label={t("saved")}>{t("savedUpTo", { amount: saving.saved.amount })}</Row>
        <Row label={tCosts("total")}>{money.range(saving.total)}</Row>
      </dl>
      <p className={ui.hint}>{fits(saving.total)}</p>
      {dates && (
        <Link
          href={{
            pathname: `/trip/${trip.destinationId}/budget`,
            query: { from: trip.origin, depart: dates.departOn, return: dates.returnOn },
          }}
          className={`${ui.button} ${ui.secondary}`}
          aria-label={`${action}: ${title}`}
        >
          {action}
        </Link>
      )}
    </li>
  );
}

type SuggestionProps = {
  suggestion: Suggestion;
  origin: string;
  destination: Destination | undefined;
  ticketOnly: boolean;
};

function SuggestionCard({ suggestion, origin, destination, ticketOnly }: SuggestionProps) {
  const t = useTranslations("budget");
  const tVisa = useTranslations("visa");
  const tFare = useTranslations("fare");
  const tCosts = useTranslations("costs");
  const money = useMoney();
  if (!destination) return null;
  const { fare, visa, shortfall } = suggestion;
  const name = `${destination.city}, ${destination.country}`;
  return (
    <li className={styles.card}>
      <h3>{name}</h3>
      <dl className={styles.rows}>
        <Row label={ticketOnly ? tCosts("ticket") : t("total")}>{money.range(suggestion.total)}</Row>
        {shortfall && <Row label={t("short")}>{money.shortfall(shortfall)}</Row>}
        <Row label={tFare("outbound")}>{tFare("transfers", { count: fare.outboundTransfers })}</Row>
        <Row label={tFare("return")}>{tFare("transfers", { count: fare.returnTransfers })}</Row>
        <Row label={tVisa("title")} note={visa.warningLevel === "yellow" ? tVisa("tight") : null}>
          {tVisa(visa.requirement)}
        </Row>
      </dl>
      {!ticketOnly && suggestion.insuranceCostIncluded === false && (
        <p className={ui.hint}>{tCosts("insuranceExcluded")}</p>
      )}
      <Link
        href={{
          pathname: `/trip/${destination.id}`,
          query: { from: origin, depart: suggestion.departOn, return: suggestion.returnOn },
        }}
        className={`${ui.button} ${ui.secondary}`}
        aria-label={`${t("view")}: ${name}`}
      >
        {t("view")}
      </Link>
    </li>
  );
}
