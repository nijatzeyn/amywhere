import type { Metadata } from "next";
import { getLocale, getTranslations } from "next-intl/server";
import { cookies } from "next/headers";
import { connection } from "next/server";
import { Suspense } from "react";
import { ComingSoon } from "@/components/ComingSoon";
import { Header } from "@/components/Header";
import { SearchForm } from "@/components/SearchForm";
import { TripIdeas } from "@/components/TripIdeas";
import { routing } from "@/i18n/routing";
import { getDestinations, getOrigin } from "@/lib/api";
import { brand, shareImage } from "@/lib/brand";
import { CITIZENSHIP_COOKIE, parseCitizenship } from "@/lib/citizenship";
import { todayInBaku } from "@/lib/dates";
import { parseTripQuery } from "@/lib/search";
import { isComingSoon } from "@/lib/site";
import styles from "./page.module.css";

export async function generateMetadata(): Promise<Metadata> {
  await connection();
  const [locale, t, tSoon] = await Promise.all([getLocale(), getTranslations("meta"), getTranslations("soon")]);
  const title = isComingSoon() ? `${brand.name}: ${tSoon("title")}` : brand.name;
  const description = isComingSoon() ? tSoon("text") : t("description");
  return {
    title: { absolute: title },
    description,
    alternates: {
      canonical: `/${locale}`,
      languages: Object.fromEntries(routing.locales.map((code) => [code, `/${code}`])),
    },
    openGraph: {
      type: "website",
      siteName: brand.name,
      title,
      description,
      url: `/${locale}`,
      locale,
      images: [shareImage],
    },
  };
}

export default async function SearchPage({ searchParams }: PageProps<"/[locale]">) {
  await connection();
  if (isComingSoon()) return <ComingSoon />;

  const [params, locale, t, tSurprise, cookieStore] = await Promise.all([
    searchParams,
    getLocale(),
    getTranslations("meta"),
    getTranslations("surprise"),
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
          {trip.mode === "surprise" ? (
            <>
              <h1>{tSurprise("heading")}</h1>
              <p>{tSurprise("description")}</p>
            </>
          ) : (
            <>
              <h1 lang="en">{brand.slogan}</h1>
              <p>{t("description")}</p>
            </>
          )}
        </div>
        <div className={styles.panel}>
          <SearchForm
            key={trip.mode}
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
