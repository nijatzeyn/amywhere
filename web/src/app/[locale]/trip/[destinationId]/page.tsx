import type { Metadata } from "next";
import { getLocale, getTranslations } from "next-intl/server";
import { notFound } from "next/navigation";
import { Alert } from "@/components/Alert";
import { Header } from "@/components/Header";
import ui from "@/components/ui.module.css";
import { redirect } from "@/i18n/navigation";
import { getDestinations, getOrigin } from "@/lib/api";
import { formatRange } from "@/lib/date-format";
import { tripDays } from "@/lib/dates";
import { parseTripQuery, toQuery } from "@/lib/search";

type Props = PageProps<"/[locale]/trip/[destinationId]">;

async function findDestination(params: Props["params"]) {
  const { destinationId } = await params;
  const destinations = await getDestinations(await getLocale());
  return destinations.find((item) => item.id === destinationId) ?? notFound();
}

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  return { title: (await findDestination(params)).city };
}

/** Shell only: price, visa, costs and events are the next increment. */
export default async function TripPage({ params, searchParams }: Props) {
  const locale = await getLocale();
  const destination = await findDestination(params);
  const trip = { ...parseTripQuery(await searchParams), to: destination.id };
  if (!trip.depart || !trip.return || trip.return < trip.depart) {
    return redirect({ href: { pathname: "/", query: toQuery(trip) }, locale });
  }
  const [origin, t, tCommon] = await Promise.all([
    getOrigin(trip.from, locale),
    getTranslations("trip"),
    getTranslations("common"),
  ]);
  const days = tripDays(trip.depart, trip.return);
  return (
    <>
      <Header trip={trip} back />
      <main className={ui.page}>
        <h1 className={ui.title}>
          {destination.city}, {destination.country}
        </h1>
        <p>
          {formatRange(trip.depart, trip.return, locale)}
          <br />
          {tCommon("daysNights", { days, nights: days - 1 })}
          <br />
          {t("from", { city: origin?.city ?? trip.from })}
        </p>
        <Alert title={t("pending")}>{t("pendingHint")}</Alert>
      </main>
    </>
  );
}
