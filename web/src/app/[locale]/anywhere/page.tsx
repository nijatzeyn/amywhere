import type { Metadata } from "next";
import { getLocale, getTranslations } from "next-intl/server";
import { Suspense } from "react";
import { Header } from "@/components/Header";
import { AnywhereList } from "@/components/trip/AnywhereList";
import { SectionState } from "@/components/trip/SectionState";
import { TripLine } from "@/components/trip/TripLine";
import trip from "@/components/trip/trip.module.css";
import ui from "@/components/ui.module.css";
import { getAnywhere, getDestinations } from "@/lib/api";
import type { Anywhere } from "@/lib/api/types";
import { loadDates } from "@/lib/load-trip";
import { ANYWHERE } from "@/lib/search";

type Trip = Awaited<ReturnType<typeof loadDates>>;

export async function generateMetadata(): Promise<Metadata> {
  return { title: (await getTranslations("anywhere"))("title") };
}

async function Results({ place, citizenship }: Trip) {
  let result: Anywhere;
  try {
    result = await getAnywhere({ ...place, citizenship });
  } catch (error) {
    console.error("City list failed to load", error);
    return <SectionState failed />;
  }
  return (
    <AnywhereList
      result={result}
      place={place}
      destinations={await getDestinations(await getLocale())}
      hasCitizenship={citizenship !== null}
    />
  );
}

export default async function AnywherePage({ searchParams }: PageProps<"/[locale]/anywhere">) {
  const loaded = await loadDates(searchParams, { to: ANYWHERE });
  const t = await getTranslations("anywhere");
  return (
    <>
      <Header trip={loaded.query} back />
      <main className={`${ui.page} ${trip.wide}`}>
        <h1 className={ui.title}>{t("title")}</h1>
        <TripLine place={loaded.place} />
        <Suspense key={JSON.stringify(loaded.place)} fallback={<SectionState />}>
          <Results {...loaded} />
        </Suspense>
      </main>
    </>
  );
}
