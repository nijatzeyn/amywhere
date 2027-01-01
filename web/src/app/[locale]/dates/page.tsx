import type { Metadata } from "next";
import { getTranslations } from "next-intl/server";
import { Calendar } from "@/components/Calendar";
import { Header } from "@/components/Header";
import ui from "@/components/ui.module.css";
import { todayInBaku } from "@/lib/dates";
import { parseTripQuery } from "@/lib/search";

export async function generateMetadata(): Promise<Metadata> {
  return { title: (await getTranslations("dates"))("title") };
}

export default async function DatesPage({ searchParams }: PageProps<"/[locale]/dates">) {
  const [params, t] = await Promise.all([searchParams, getTranslations("dates")]);
  const trip = parseTripQuery(params);
  return (
    <>
      <Header trip={trip} back />
      <main className={ui.page}>
        <h1 className={ui.title}>{t("title")}</h1>
        <Calendar trip={trip} today={todayInBaku()} />
      </main>
    </>
  );
}
