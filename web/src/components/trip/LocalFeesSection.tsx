import { getTranslations } from "next-intl/server";
import type { TripKey } from "@/lib/api";
import type { LocalFee } from "@/lib/api/types";
import { ContentSection } from "./ContentSection";
import { loadContent } from "./load-content";
import { Row } from "./Row";
import { SourceLine } from "./SourceLine";
import styles from "./trip.module.css";

export async function LocalFeesSection({ trip }: { trip: TripKey }) {
  const [content, t, tTrip, tFare] = await Promise.all([
    loadContent(trip),
    getTranslations("fees"),
    getTranslations("trip"),
    getTranslations("fare"),
  ]);

  function price({ percent, localAmount, amount, unit }: LocalFee) {
    if (percent !== null) return `${percent}% ${t(unit)}`;
    if (!localAmount) return tTrip("noData");
    const original = `${localAmount.amount}\u00a0${localAmount.currency}`;
    return localAmount.currency === "AZN" || !amount
      ? original
      : `${tFare("price", { amount: amount.max })} (${original})`;
  }

  return (
    <ContentSection id="fees" title={t("title")} none={t("none")} items={content ? content.localFees : undefined}>
      {(fee) => (
        <li key={fee.id} className={styles.card}>
          <h3>{fee.name}</h3>
          <dl className={styles.rows}>
            <Row label={t(fee.obligation)} note={fee.localAmount && t(fee.unit)}>
              {price(fee)}
            </Row>
          </dl>
          {fee.reason && <p>{fee.reason}</p>}
          {fee.appliesTo && <p>{fee.appliesTo}</p>}
          <p>
            {fee.maxNights !== null && t("maxNights", { count: fee.maxNights })}{" "}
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
