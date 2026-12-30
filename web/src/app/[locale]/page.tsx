import { getLocale, getTranslations } from "next-intl/server";
import { cookies } from "next/headers";
import { Suspense } from "react";
import { Header } from "@/components/Header";
import { SearchForm } from "@/components/SearchForm";
import { TripIdeas } from "@/components/TripIdeas";
import { getDestinations, getOrigin } from "@/lib/api";
import { brand } from "@/lib/brand";
import { CITIZENSHIP_COOKIE, parseCitizenship } from "@/lib/citizenship";
import { todayInBaku } from "@/lib/dates";
import { parseTripQuery } from "@/lib/search";
import styles from "./page.module.css";

export default async function SearchPage({ searchParams }: PageProps<"/[locale]">) {
  const [params, locale, t, cookieStore] = await Promise.all([
    searchParams,
    getLocale(),
    getTranslations("meta"),
    cookies(),
  ]);
  const trip = parseTripQuery(params);
  const citizenship = parseCitizenship(cookieStore.get(CITIZENSHIP_COOKIE)?.value);
  const [destinations, origin] = await Promise.all([getDestinations(locale), getOrigin(trip.from, locale)]);

  return (
    <>
      <Header trip={trip} overlay />
      <main>
        <div className={styles.hero}>
          <h1 lang="en">{brand.slogan}</h1>
          <p>{t("description")}</p>
        </div>
        <div className={styles.panel}>
          <SearchForm
            trip={trip}
            origin={origin}
            destination={destinations.find((item) => item.id === trip.to) ?? null}
            citizenship={citizenship}
            today={todayInBaku()}
          />
        </div>
        <Suspense>
          <div className={styles.ideas}>
            <TripIdeas
              origin={trip.from}
              originCity={origin?.city ?? trip.from}
              citizenship={citizenship}
              destinations={destinations}
            />
          </div>
        </Suspense>
      </main>
    </>
  );
}
