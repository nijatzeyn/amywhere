import { getLocale, getTranslations } from "next-intl/server";
import type { TripKey } from "@/lib/api";
import { formatLong, formatRange } from "@/lib/date-format";
import { ContentSection } from "./ContentSection";
import { loadContent } from "./load-content";
import { SourceLine } from "./SourceLine";
import styles from "./trip.module.css";

export async function EventsSection({ trip }: { trip: TripKey }) {
  const [content, t, locale] = await Promise.all([loadContent(trip), getTranslations("events"), getLocale()]);
  return (
    <ContentSection id="events" title={t("title")} none={t("none")} items={content ? content.events : undefined}>
      {(event) => (
        <li key={event.id} className={styles.card}>
          <h3>{event.name}</h3>
          <p>
            {event.startsOn === event.endsOn
              ? formatLong(event.startsOn, locale)
              : formatRange(event.startsOn, event.endsOn, locale)}
          </p>
          <p>
            {event.placement === "duringTrip"
              ? t("duringTrip")
              : t(event.shiftDays < 0 ? "ifEarlier" : "ifLater", { count: Math.abs(event.shiftDays) })}
          </p>
          {event.description && <p>{event.description}</p>}
          {event.note && <p>{event.note}</p>}
          <SourceLine
            url={event.sourceUrl}
            checkedAt={event.checkedAt}
            isStale={event.isStale}
            status={event.dateConfirmed ? undefined : t("unconfirmed")}
          />
        </li>
      )}
    </ContentSection>
  );
}
