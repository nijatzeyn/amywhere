import type { Metadata } from "next";
import { getLocale, getTranslations } from "next-intl/server";
import { CityPicker } from "@/components/CityPicker";
import { routing } from "@/i18n/routing";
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
  // People type the name they know, so a city is found by its name in any of the languages.
  const everyLanguage = (await Promise.all(routing.locales.map(getDestinations))).flat();
  const found = new Set(
    everyLanguage.filter((item) => matchesName(search, [item.city, item.country])).map((item) => item.id),
  );
  const cities = (await getDestinations(locale))
    .filter((item) => item.iata !== trip.from && found.has(item.id))
    .sort((a, b) => compare(a.country, b.country) || compare(a.city, b.city))
    .map(({ id, city, country }) => ({ value: id, city, country }));
  return <CityPicker kind="to" trip={trip} search={search} cities={cities} />;
}
