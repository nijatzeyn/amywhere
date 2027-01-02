import { getLocale, getTranslations } from "next-intl/server";
import { Link } from "@/i18n/navigation";
import { getVisa, type TripKey } from "@/lib/api";
import type { LocalMoney, Maybe, Money, Visa, VisaField } from "@/lib/api/types";
import { formatLong } from "@/lib/date-format";
import { toQuery, type TripQuery } from "@/lib/search";
import { Alert } from "../Alert";
import ui from "../ui.module.css";
import { Row } from "./Row";
import { SectionState } from "./SectionState";
import { SourceLine } from "./SourceLine";
import styles from "./trip.module.css";

async function load(trip: TripKey): Promise<Maybe<Visa> | null> {
  try {
    return await getVisa(trip.destinationId, trip.departOn, trip.citizenship, await getLocale());
  } catch (error) {
    console.error("Visa failed to load", error);
    return null;
  }
}

/** Sits next to the price: a cheap ticket is useless without enough time for the visa. */
export async function VisaWarning({ trip }: { trip: TripKey }) {
  const [result, t] = await Promise.all([load(trip), getTranslations("visa")]);
  if (!result) return <Alert title={t("checkFailed")}>{t("unknownHint")}</Alert>;
  const visa = result.value;
  if (!visa || visa.warningLevel === "none") return null;
  return visa.warningLevel === "red" ? (
    <Alert tone="risk" title={t("late")}>
      {t("lateHint", { left: visa.daysLeft, cutoff: visa.cutoffDays })}
    </Alert>
  ) : (
    <Alert tone="warning" title={t("tight")}>
      {t("tightHint", { left: visa.daysLeft, buffer: visa.bufferDays })}
    </Alert>
  );
}

type Props = { trip: TripKey; query: TripQuery; livesAbroad: boolean };

export async function VisaSection({ trip, query, livesAbroad }: Props) {
  const [result, t] = await Promise.all([load(trip), getTranslations("visa")]);
  if (!result) return <SectionState failed />;
  if (!result.value) {
    return result.reason === "CITIZENSHIP_REQUIRED" ? (
      <Alert title={t("chooseCitizenship")}>
        <Link href={{ pathname: "/settings", query: toQuery(query) }}>{t("choose")}</Link>
      </Alert>
    ) : (
      <Alert title={t("unknown")}>{t("unknownHint")}</Alert>
    );
  }
  return <VisaCard visa={result.value} livesAbroad={livesAbroad} />;
}

async function VisaCard({ visa, livesAbroad }: { visa: Visa; livesAbroad: boolean }) {
  const [t, tTrip, tFare, locale] = await Promise.all([
    getTranslations("visa"),
    getTranslations("trip"),
    getTranslations("fare"),
    getLocale(),
  ]);
  const textLang = visa.contentLocale === locale ? undefined : visa.contentLocale;

  function fee(manats: Money | null, local: LocalMoney | null) {
    if (!local) return null;
    const original = `${local.amount} ${local.currency}`;
    if (local.currency === "AZN" || !manats) return original;
    return `${tFare("price", { amount: manats.amount })} (${original})`;
  }

  /** A missing field is shown as missing only when the source was checked for it. */
  function row(field: Exclude<VisaField, "insurance" | "notes">, value: string | null, lang?: string) {
    const status = visa.fieldStatuses.find((item) => item.field === field)?.status;
    if (!value && !status) return null;
    return (
      <Row
        label={t(field)}
        note={value && status && status !== "missing" ? tTrip(status) : null}
        lang={value ? lang : undefined}
      >
        {value ?? tTrip("noData")}
      </Row>
    );
  }

  const { processingDays: processing, applyCountryCode } = visa;
  return (
    <div className={styles.card}>
      <h3>{visa.requirement === "none" ? t("headingNone") : t(visa.requirement)}</h3>
      <dl className={styles.rows}>
        {visa.type && (
          <Row label={t("type")} lang={textLang}>
            {visa.type}
          </Row>
        )}
        {row("applyAt", visa.applyAt, textLang)}
        {visa.appliesInOtherCountry && applyCountryCode && (
          <Row label={t("applyCountry")}>
            {new Intl.DisplayNames([locale], { type: "region" }).of(applyCountryCode)}
          </Row>
        )}
        {row(
          "processingDays",
          processing &&
            (processing.min === processing.max ? t("days", { count: processing.min }) : t("daysRange", processing)),
        )}
        {row("applicationOpensAt", visa.applicationOpensAt && formatLong(visa.applicationOpensAt, locale))}
        {row("fee", fee(visa.fee, visa.localFee))}
        {row("serviceFee", fee(visa.serviceFee, visa.localServiceFee))}
        {row("allowedStayDays", visa.allowedStayDays === null ? null : t("days", { count: visa.allowedStayDays }))}
        {row("passportValidity", visa.passportValidity, textLang)}
      </dl>
      {visa.notes.length > 0 && (
        <>
          <h3>{t("notes")}</h3>
          <ul className={styles.list} lang={textLang}>
            {visa.notes.map((note) => (
              <li key={note}>{note}</li>
            ))}
          </ul>
        </>
      )}
      {livesAbroad && visa.requirement !== "none" && <p>{t("otherResidence")}</p>}
      {textLang && <p className={ui.hint}>{t("azOnly")}</p>}
      <SourceLine url={visa.sourceUrl} checkedAt={visa.checkedAt} isStale={visa.isStale} status={t(visa.status)}>
        <a href={visa.officialUrl} target="_blank" rel="noopener">
          {t("official")}
        </a>
      </SourceLine>
    </div>
  );
}
