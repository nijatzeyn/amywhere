import type { Metadata } from "next";
import { getLocale, getTranslations } from "next-intl/server";
import { CityPicker } from "@/components/CityPicker";
import { searchOrigins } from "@/lib/api";
import { parseSearchText, parseTripQuery } from "@/lib/search";

export async function generateMetadata(): Promise<Metadata> {
  return { title: (await getTranslations("picker"))("fromTitle") };
}

export default async function OriginPage({ searchParams }: PageProps<"/[locale]/from">) {
  const [params, locale] = await Promise.all([searchParams, getLocale()]);
  const search = parseSearchText(params);
  const origins = await searchOrigins(search, locale);
  return (
    <CityPicker
      kind="from"
      trip={parseTripQuery(params)}
      search={search}
      cities={origins.map(({ iata, city, country }) => ({ value: iata, city, country }))}
    />
  );
}
