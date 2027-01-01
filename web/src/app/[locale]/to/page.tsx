import type { Metadata } from "next";
import { getLocale, getTranslations } from "next-intl/server";
import { CityPicker } from "@/components/CityPicker";
import { getDestinations } from "@/lib/api";
import { matchesName, parseSearchText, parseTripQuery } from "@/lib/search";

export async function generateMetadata(): Promise<Metadata> {
  return { title: (await getTranslations("picker"))("toTitle") };
}

export default async function DestinationPage({ searchParams }: PageProps<"/[locale]/to">) {
  const [params, locale] = await Promise.all([searchParams, getLocale()]);
  const trip = parseTripQuery(params);
  const search = parseSearchText(params);
  const { compare } = new Intl.Collator(locale);
  const cities = (await getDestinations(locale))
    .filter((item) => item.iata !== trip.from)
    .filter((item) => matchesName(search, [item.city, item.country]))
    .sort((a, b) => compare(a.country, b.country) || compare(a.city, b.city))
    .map(({ id, city, country }) => ({ value: id, city, country }));
  return <CityPicker kind="to" trip={trip} search={search} cities={cities} />;
}
