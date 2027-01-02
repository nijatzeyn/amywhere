import { useTranslations } from "next-intl";
import { getLocale, getTranslations } from "next-intl/server";
import { Suspense } from "react";
import { Link } from "@/i18n/navigation";
import { getFlightPrice, type TripKey } from "@/lib/api";
import type { Fare, FlightPrice } from "@/lib/api/types";
import { formatLong, formatRange } from "@/lib/date-format";
import { tripDays } from "@/lib/dates";
import { Alert } from "../Alert";
import ui from "../ui.module.css";
import { Row } from "./Row";
import { RiskLine } from "./RisksSection";
import { VisaWarning } from "./VisaSection";
import styles from "./trip.module.css";

export async function FareCard({ trip }: { trip: TripKey }) {
  let result: FlightPrice | null = null;
  try {
    result = await getFlightPrice(trip);
  } catch (error) {
    console.error("Fare failed to load", error);
  }
  const t = await getTranslations("fare");

  if (result?.fare.value) {
    return (
      <div className={styles.card}>
        <FareDetails fare={result.fare.value} />
        <BeforeTicket trip={trip} />
        <TicketLink href={result.deeplink} label={t("buy")} hint={t("external")} />
      </div>
    );
  }

  const noFare = result?.fare.reason === "NO_FARE";
  return (
    <>
      {result?.alternativeDates.length ? (
        <NearbyDates trip={trip} fares={result.alternativeDates} />
      ) : (
        <Alert title={t(noFare ? "none" : "unavailable")}>{t(noFare ? "noneHint" : "unavailableHint")}</Alert>
      )}
      <BeforeTicket trip={trip} />
      {result && <TicketLink href={result.deeplink} label={t("seeOnSite")} hint={t("external")} />}
    </>
  );
}

/** Warnings keep their place above the ticket button even while they load, so nobody buys without seeing them. */
function BeforeTicket({ trip }: { trip: TripKey }) {
  const t = useTranslations("visa");
  return (
    <>
      <Suspense fallback={<p className={ui.hint}>{t("checking")}</p>}>
        <VisaWarning trip={trip} />
      </Suspense>
      <Suspense>
        <RiskLine trip={trip} />
      </Suspense>
    </>
  );
}

async function FareDetails({ fare }: { fare: Fare }) {
  const [t, locale] = await Promise.all([getTranslations("fare"), getLocale()]);
  return (
    <>
      <h2 className={ui.hint}>{t("title")}</h2>
      <p className={styles.price}>{t("price", { amount: fare.price.amount })}</p>
      <dl className={styles.rows}>
        <Row label={t("outbound")}>{t("transfers", { count: fare.outboundTransfers })}</Row>
        <Row label={t("return")}>{t("transfers", { count: fare.returnTransfers })}</Row>
      </dl>
      <p className={ui.hint}>
        {t("updated", { date: formatLong(fare.foundAt, locale) })}. {t("mayChange")}
      </p>
    </>
  );
}

function TicketLink({ href, label, hint }: { href: string; label: string; hint: string }) {
  return (
    <div className={ui.stack}>
      <a href={href} target="_blank" rel="noopener sponsored" className={ui.button} aria-describedby="ticket-hint">
        {label}
      </a>
      <p id="ticket-hint" className={ui.hint}>
        {hint}
      </p>
    </div>
  );
}

async function NearbyDates({ trip, fares }: { trip: TripKey; fares: FlightPrice["alternativeDates"] }) {
  const [t, tVisa, locale] = await Promise.all([getTranslations("fare"), getTranslations("visa"), getLocale()]);
  return (
    <div className={styles.card}>
      <h2 className={styles.title}>{t("nearby")}</h2>
      <p className={ui.hint}>
        {t("nearbyHint", {
          range: formatRange(trip.departOn, trip.returnOn, locale),
          days: tripDays(trip.departOn, trip.returnOn),
        })}
      </p>
      <ul className={styles.dates}>
        {fares.map((fare) => {
          const range = formatRange(fare.departOn, fare.returnOn, locale);
          const price = t("price", { amount: fare.price.amount });
          return (
            <li key={fare.departOn}>
              <div>
                <strong>{range}</strong>
                <p>{price}</p>
                <p className={ui.hint}>{t("updated", { date: formatLong(fare.foundAt, locale) })}</p>
                {fare.visaWarningLevel === "red" && <p className={styles.late}>{tVisa("late")}</p>}
                {fare.visaWarningLevel === "yellow" && <p className={ui.hint}>{tVisa("tight")}</p>}
              </div>
              <Link
                href={{
                  pathname: `/trip/${trip.destinationId}`,
                  query: { from: trip.origin, depart: fare.departOn, return: fare.returnOn },
                }}
                className={styles.open}
                aria-label={`${t("open")}: ${range}, ${price}`}
              >
                {t("open")}
              </Link>
            </li>
          );
        })}
      </ul>
      <p className={ui.hint}>{t("mayChange")}</p>
    </div>
  );
}
