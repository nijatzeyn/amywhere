import type { Metadata } from "next";
import { getLocale, getTranslations } from "next-intl/server";
import { Suspense } from "react";
import { Header } from "@/components/Header";
import { BudgetCheck } from "@/components/trip/BudgetCheck";
import { CostSection } from "@/components/trip/CostSection";
import { EventsSection } from "@/components/trip/EventsSection";
import { FareCard } from "@/components/trip/FareCard";
import { LocalFeesSection } from "@/components/trip/LocalFeesSection";
import { PlacesSection } from "@/components/trip/PlacesSection";
import { RisksSection } from "@/components/trip/RisksSection";
import { SectionState } from "@/components/trip/SectionState";
import { VisaSection } from "@/components/trip/VisaSection";
import trip from "@/components/trip/trip.module.css";
import ui from "@/components/ui.module.css";
import { Link } from "@/i18n/navigation";
import { getOrigin, isMock } from "@/lib/api";
import { brand } from "@/lib/brand";
import { cardPath, cardSizes } from "@/lib/card";
import { formatRange } from "@/lib/date-format";
import { tripDays } from "@/lib/dates";
import { landscapeStyle } from "@/lib/landscape";
import { findDestination, loadTrip } from "@/lib/load-trip";
import { parseTripQuery, toQuery } from "@/lib/search";
import styles from "./page.module.css";

type Props = PageProps<"/[locale]/trip/[destinationId]">;

export async function generateMetadata({ params, searchParams }: Props): Promise<Metadata> {
  const [{ id, city, country }, locale, query] = await Promise.all([
    findDestination(params),
    getLocale(),
    searchParams.then(parseTripQuery),
  ]);
  const image = cardPath(locale, id, query, "link");
  return {
    title: city,
    openGraph: { siteName: brand.name, title: `${city}, ${country}`, images: [{ ...cardSizes.link, url: image }] },
  };
}

export default async function TripPage({ params, searchParams }: Props) {
  const locale = await getLocale();
  const { destination, query, place, citizenship } = await loadTrip(params, searchParams);
  const [origin, t, tVisa, tCosts] = await Promise.all([
    getOrigin(query.from, locale),
    getTranslations("trip"),
    getTranslations("visa"),
    getTranslations("costs"),
  ]);
  const key = { ...place, citizenship };

  return (
    <>
      <Header trip={query} back overlay />
      <main>
        <div className={styles.hero} style={landscapeStyle(destination.id)}>
          <h1>
            {destination.city}, {destination.country}
          </h1>
          <p>
            {t("summary", {
              range: formatRange(place.departOn, place.returnOn, locale),
              days: tripDays(place.departOn, place.returnOn),
              city: origin?.city ?? query.from,
            })}
          </p>
          {isMock && <p>{t("sample")}</p>}
        </div>
        {/* Each part loads on its own, so a slow source never holds back the rest. */}
        <div className={styles.layout} key={JSON.stringify(key)}>
          <section className={styles.aside} aria-label={t("aside")}>
            <Suspense fallback={<SectionState />}>
              <FareCard trip={key} />
            </Suspense>
            <BudgetCheck trip={place} query={query} />
            <Link
              href={{ pathname: `/trip/${destination.id}/share`, query: toQuery({ ...query, to: null }) }}
              className={`${ui.button} ${ui.secondary}`}
            >
              {t("share")}
            </Link>
          </section>
          <div className={styles.details}>
            <section className={trip.section} aria-labelledby="visa-title">
              <h2 id="visa-title" className={trip.title}>
                {tVisa("title")}
              </h2>
              <Suspense fallback={<SectionState />}>
                <VisaSection trip={key} query={query} livesAbroad={origin !== null && origin.countryCode !== "AZ"} />
              </Suspense>
            </section>
            <Suspense>
              <RisksSection trip={key} />
            </Suspense>
            <section className={trip.section} aria-labelledby="costs-title">
              <h2 id="costs-title" className={trip.title}>
                {tCosts("title")}
              </h2>
              <Suspense fallback={<SectionState />}>
                <CostSection trip={key} />
              </Suspense>
            </section>
            <Suspense>
              <EventsSection trip={key} />
              <LocalFeesSection trip={key} />
              <PlacesSection trip={key} />
            </Suspense>
          </div>
        </div>
      </main>
    </>
  );
}
