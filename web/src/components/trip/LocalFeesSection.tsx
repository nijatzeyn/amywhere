import { getTranslations } from "next-intl/server";
import type { TripKey } from "@/lib/api";
import type { LocalFee, MoneyRange } from "@/lib/api/types";
import { ContentSection } from "./ContentSection";
import { loadContent } from "./load-content";
import { Row } from "./Row";
import { SourceLine } from "./SourceLine";
import styles from "./trip.module.css";

export async function LocalFeesSection({ trip }: { trip: TripKey }) {
  const [content, t, tTrip, tCosts] = await Promise.all([
    loadContent(trip),
    getTranslations("fees"),
    getTranslations("trip"),
    getTranslations("costs"),
  ]);

  const rate = ({ unit, rate, currency }: LocalFee["basis"]) =>
    rate === null ? null : unit === "lodgingPercent" ? `${rate}% ${t(unit)}` : `${rate}\u00a0${currency}, ${t(unit)}`;
  const total = ({ min, max }: MoneyRange) =>
    min === max ? tCosts("amount", { amount: max }) : tCosts("range", { min, max });

  return (
    <ContentSection id="fees" title={t("title")} none={t("none")} items={content ? content.localFees : undefined}>
      {(fee) => (
        <li key={fee.id} className={styles.card}>
          <h3>{fee.name}</h3>
          <dl className={styles.rows}>
            <Row label={t(fee.obligation)} note={fee.amount && rate(fee.basis)}>
              {fee.amount ? total(fee.amount) : (rate(fee.basis) ?? tTrip("noData"))}
            </Row>
          </dl>
          {fee.reason && <p>{fee.reason}</p>}
          {fee.appliesTo && <p>{fee.appliesTo}</p>}
          <p>
            {fee.basis.maxNights !== null && t("maxNights", { count: fee.basis.maxNights })}{" "}
            {t(fee.includedInTotal ? "included" : "notIncluded")}
          </p>
          <SourceLine
            url={fee.sourceUrl}
            checkedAt={fee.checkedAt}
            isStale={fee.isStale}
            status={fee.status === "confirmed" ? undefined : `${tTrip(fee.status)}.`}
          />
        </li>
      )}
    </ContentSection>
  );
}
