import type { Metadata } from "next";
import { getLocale, getTranslations } from "next-intl/server";
import { Header } from "@/components/Header";
import { BudgetOffers } from "@/components/trip/BudgetOffers";
import ui from "@/components/ui.module.css";
import { getDestinations, isMock } from "@/lib/api";
import { formatRange } from "@/lib/date-format";
import { tripDays } from "@/lib/dates";
import { findDestination, loadTrip } from "@/lib/load-trip";

type Props = PageProps<"/[locale]/trip/[destinationId]/budget">;

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const [{ city }, t] = await Promise.all([findDestination(params), getTranslations("budget")]);
  return { title: t("pageTitle", { city }) };
}

export default async function BudgetPage({ params, searchParams }: Props) {
  const locale = await getLocale();
  const { destination, query, place } = await loadTrip(params, searchParams);
  const [destinations, t, tIdeas, tTrip] = await Promise.all([
    getDestinations(locale),
    getTranslations("budget"),
    getTranslations("ideas"),
    getTranslations("trip"),
  ]);
  return (
    <>
      <Header trip={query} back={`/trip/${destination.id}`} />
      <main className={ui.page}>
        <h1 className={ui.title}>{t("pageTitle", { city: destination.city })}</h1>
        <p>
          {tIdeas("dates", {
            range: formatRange(place.departOn, place.returnOn, locale),
            days: tripDays(place.departOn, place.returnOn),
          })}
        </p>
        {isMock && <p className={ui.hint}>{tTrip("sample")}</p>}
        <BudgetOffers
          key={`${place.departOn} ${place.returnOn}`}
          trip={place}
          query={query}
          destinations={destinations}
        />
      </main>
    </>
  );
}
