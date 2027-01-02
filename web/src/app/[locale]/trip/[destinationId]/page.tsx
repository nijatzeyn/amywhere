import type { Metadata } from "next";
import { getLocale, getTranslations } from "next-intl/server";
import { cookies } from "next/headers";
import { notFound } from "next/navigation";
import { Suspense } from "react";
import { Header } from "@/components/Header";
import { BudgetCheck } from "@/components/trip/BudgetCheck";
import { CostSection } from "@/components/trip/CostSection";
import { FareCard } from "@/components/trip/FareCard";
import { PlacesSection } from "@/components/trip/PlacesSection";
import { SectionState } from "@/components/trip/SectionState";
import { VisaSection, VisaWarning } from "@/components/trip/VisaSection";
import trip from "@/components/trip/trip.module.css";
import { redirect } from "@/i18n/navigation";
import { getDestinations, getOrigin, isMock } from "@/lib/api";
import { CITIZENSHIP_COOKIE, parseCitizenship } from "@/lib/citizenship";
import { formatRange } from "@/lib/date-format";
import { todayInBaku, tripDays } from "@/lib/dates";
import { parseTripQuery, toQuery, validateSearch } from "@/lib/search";
import styles from "./page.module.css";

type Props = PageProps<"/[locale]/trip/[destinationId]">;

async function findDestination(params: Props["params"]) {
  const { destinationId } = await params;
  const destinations = await getDestinations(await getLocale());
  return destinations.find((item) => item.id === destinationId) ?? notFound();
}

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  return { title: (await findDestination(params)).city };
}

export default async function TripPage({ params, searchParams }: Props) {
  const locale = await getLocale();
  const destination = await findDestination(params);
  const query = { ...parseTripQuery(await searchParams), to: destination.id };
  const citizenship = parseCitizenship((await cookies()).get(CITIZENSHIP_COOKIE)?.value);
  const errors = validateSearch({
    trip: query,
    destinationIata: destination.iata,
    citizenship,
    budget: "",
    today: todayInBaku(),
  });
  // A shared link can be old or edited by hand: let the person fix it in the search form.
  if (!query.depart || !query.return || errors.to || errors.depart || errors.return) {
    return redirect({ href: { pathname: "/", query: toQuery(query) }, locale });
  }

  const [origin, t, tVisa, tCosts] = await Promise.all([
    getOrigin(query.from, locale),
    getTranslations("trip"),
    getTranslations("visa"),
    getTranslations("costs"),
  ]);
  const place = { destinationId: destination.id, origin: query.from, departOn: query.depart, returnOn: query.return };
  const key = { ...place, citizenship };

  return (
    <>
      <Header trip={query} back overlay />
      <main>
        <div className={styles.hero}>
          <h1>
            {destination.city}, {destination.country}
          </h1>
          <p>
            {t("summary", {
              range: formatRange(query.depart, query.return, locale),
              days: tripDays(query.depart, query.return),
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
            <Suspense>
              <VisaWarning trip={key} />
            </Suspense>
            <BudgetCheck trip={place} query={query} />
          </section>
          <div className={styles.details}>
            <section className={trip.section} aria-labelledby="visa-title">
              <h2 id="visa-title" className={trip.title}>
                {tVisa("title")}
              </h2>
              <Suspense fallback={<SectionState />}>
                <VisaSection
                  trip={key}
                  query={query}
                  livesAbroad={origin !== null && origin.countryCode !== "AZ"}
                />
              </Suspense>
            </section>
            <section className={trip.section} aria-labelledby="costs-title">
              <h2 id="costs-title" className={trip.title}>
                {tCosts("title")}
              </h2>
              <Suspense fallback={<SectionState />}>
                <CostSection trip={key} />
              </Suspense>
            </section>
            <Suspense>
              <PlacesSection trip={key} />
            </Suspense>
          </div>
        </div>
      </main>
    </>
  );
}
