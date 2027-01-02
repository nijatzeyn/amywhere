import type { Metadata } from "next";
import { getLocale, getTranslations } from "next-intl/server";
import { Header } from "@/components/Header";
import { SurpriseResults } from "@/components/trip/SurpriseResults";
import { TripLine } from "@/components/trip/TripLine";
import trip from "@/components/trip/trip.module.css";
import ui from "@/components/ui.module.css";
import { redirect } from "@/i18n/navigation";
import { getDestinations } from "@/lib/api";
import { loadDates } from "@/lib/load-trip";
import { toQuery } from "@/lib/search";

export async function generateMetadata(): Promise<Metadata> {
  return { title: (await getTranslations("search"))("surprise") };
}

export default async function SurprisePage({ searchParams }: PageProps<"/[locale]/surprise">) {
  const locale = await getLocale();
  const { query, place, citizenship } = await loadDates(searchParams, { to: null, mode: "surprise" });
  // Visa rules decide what can be offered, so the search does not work without it.
  if (!citizenship) return redirect({ href: { pathname: "/", query: toQuery(query) }, locale });
  const [destinations, t] = await Promise.all([getDestinations(locale), getTranslations("search")]);
  return (
    <>
      <Header trip={query} back />
      <main className={`${ui.page} ${trip.wide}`}>
        <h1 className={ui.title}>{t("surprise")}</h1>
        <TripLine place={place} />
        <SurpriseResults place={place} query={query} destinations={destinations} />
      </main>
    </>
  );
}
