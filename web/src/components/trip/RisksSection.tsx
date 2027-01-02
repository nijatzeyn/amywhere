import { getLocale, getTranslations } from "next-intl/server";
import type { TripKey } from "@/lib/api";
import { formatRange } from "@/lib/date-format";
import { ContentSection } from "./ContentSection";
import { loadContent } from "./load-content";
import { SourceLine } from "./SourceLine";
import styles from "./trip.module.css";

/** One line above the ticket button that leads to the details. */
export async function RiskLine({ trip }: { trip: TripKey }) {
  const [content, t, locale] = await Promise.all([loadContent(trip), getTranslations("risks"), getLocale()]);
  if (!content?.risks?.length) return null;
  const kinds = [...new Set(content.risks.map((risk) => risk.kind))];
  const list = kinds.map((kind) => t(kind).toLocaleLowerCase(locale)).join(", ");
  return <a href="#risks">{t("line", { list })}</a>;
}

export async function RisksSection({ trip }: { trip: TripKey }) {
  const [content, t, tTrip, locale] = await Promise.all([
    loadContent(trip),
    getTranslations("risks"),
    getTranslations("trip"),
    getLocale(),
  ]);
  return (
    <ContentSection id="risks" title={t("title")} none={t("none")} items={content ? content.risks : undefined}>
      {(risk) => (
        <li key={risk.id} className={styles.card}>
          <h3>{t(risk.kind)}</h3>
          {risk.startsOn && risk.endsOn && <p>{formatRange(risk.startsOn, risk.endsOn, locale)}</p>}
          <p>
            <strong>{t("impact")}</strong> {risk.impact}
          </p>
          <p>
            <strong>{t("advice")}</strong> {risk.advice}
          </p>
          <SourceLine
            url={risk.sourceUrl}
            checkedAt={risk.checkedAt}
            isStale={risk.isStale}
            status={risk.status === "confirmed" ? undefined : `${tTrip(risk.status)}.`}
          />
        </li>
      )}
    </ContentSection>
  );
}
