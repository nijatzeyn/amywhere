import { getLocale, getTranslations } from "next-intl/server";
import { getContent, type TripKey } from "@/lib/api";
import type { Place } from "@/lib/api/types";
import { Row } from "./Row";
import { SectionState } from "./SectionState";
import { SourceLine } from "./SourceLine";
import styles from "./trip.module.css";

export async function PlacesSection({ trip }: { trip: TripKey }) {
  const locale = await getLocale();
  let places: Place[] = [];
  let failed = false;
  try {
    places = (await getContent(trip.destinationId, trip.departOn, trip.returnOn, locale)).places;
  } catch (error) {
    console.error("Places failed to load", error);
    failed = true;
  }
  const [t, tTrip] = await Promise.all([getTranslations("places"), getTranslations("trip")]);
  return (
    <section className={styles.section} aria-labelledby="places-title">
      <h2 id="places-title" className={styles.title}>
        {t("title")}
      </h2>
      {failed && <SectionState failed />}
      {!failed && !places.length && <p>{tTrip("notCollected")}</p>}
      {(["famous", "hiddenGem"] as const).map((kind) => {
        const group = places.filter((place) => place.kind === kind);
        return (
          group.length > 0 && (
            <section key={kind} className={styles.section} aria-labelledby={kind}>
              <h3 id={kind} className={styles.subtitle}>
                {t(kind)}
              </h3>
              <ul className={styles.grid}>
                {group.map((place) => (
                  <PlaceCard key={place.id} place={place} />
                ))}
              </ul>
            </section>
          )
        );
      })}
    </section>
  );
}

async function PlaceCard({ place }: { place: Place }) {
  const [t, tTrip, tCosts, tFare, locale] = await Promise.all([
    getTranslations("places"),
    getTranslations("trip"),
    getTranslations("costs"),
    getTranslations("fare"),
    getLocale(),
  ]);

  function price({ cost, localCost }: Place) {
    if (!localCost) return t("noPrice");
    if (localCost.max === 0) return t("free");
    const local = `${localCost.min === localCost.max ? localCost.max : `${localCost.min}–${localCost.max}`}\u00a0${localCost.currency}`;
    if (!cost || localCost.currency === "AZN") return local;
    const manats =
      cost.min === cost.max ? tFare("price", { amount: cost.max }) : tCosts("range", { min: cost.min, max: cost.max });
    return `${manats} (${local})`;
  }

  return (
    <li className={styles.card} lang={place.contentLocale === locale ? undefined : place.contentLocale}>
      <h4 className={styles.subtitle}>{place.name}</h4>
      <p>{place.description}</p>
      <dl className={styles.rows}>
        <Row label={t("cost")} note={!place.localCost || place.status === "confirmed" ? null : tTrip(place.status)}>
          {price(place)}
        </Row>
      </dl>
      {place.note && <p>{place.note}</p>}
      {place.checkBeforeVisit && <p>{t("checkBeforeVisit")}</p>}
      <SourceLine url={place.sourceUrl} checkedAt={place.checkedAt} isStale={place.isStale}>
        <a href={place.mapUrl} target="_blank" rel="noopener" aria-label={`${t("map")}: ${place.name}`}>
          {t("map")}
        </a>
      </SourceLine>
    </li>
  );
}
