import type { Metadata } from "next";
import { getLocale, getTranslations } from "next-intl/server";
import { Alert } from "@/components/Alert";
import { Header } from "@/components/Header";
import ui from "@/components/ui.module.css";
import { Link } from "@/i18n/navigation";
import { formatRange } from "@/lib/date-format";
import { findDestination } from "@/lib/load-trip";
import { parseTripQuery, toQuery } from "@/lib/search";

type Props = PageProps<"/[locale]/trip/[destinationId]/expired">;

export async function generateMetadata(): Promise<Metadata> {
  return { title: (await getTranslations("expired"))("title"), robots: { index: false } };
}

/** Shown for shared links whose dates have passed. */
export default async function ExpiredPage({ params, searchParams }: Props) {
  const [destination, query, locale, t] = await Promise.all([
    findDestination(params),
    searchParams.then(parseTripQuery),
    getLocale(),
    getTranslations("expired"),
  ]);
  const next = { from: query.from, to: destination.id, depart: null, return: null };
  return (
    <>
      <Header trip={next} back />
      <main className={ui.page}>
        <h1 className={ui.title}>
          {destination.city}, {destination.country}
        </h1>
        <Alert title={t("title")}>
          {query.depart && query.return && t("hint", { range: formatRange(query.depart, query.return, locale) })}
        </Alert>
        <Link href={{ pathname: "/dates", query: toQuery(next) }} className={ui.button}>
          {t("choose")}
        </Link>
      </main>
    </>
  );
}
