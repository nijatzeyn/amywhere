import type { Metadata } from "next";
import { getTranslations } from "next-intl/server";
import { cookies } from "next/headers";
import { Header } from "@/components/Header";
import { SettingsForm } from "@/components/SettingsForm";
import ui from "@/components/ui.module.css";
import { CITIZENSHIP_COOKIE, parseCitizenship } from "@/lib/citizenship";
import { parseTripQuery } from "@/lib/search";

export async function generateMetadata(): Promise<Metadata> {
  return { title: (await getTranslations("settings"))("title") };
}

export default async function SettingsPage({ searchParams }: PageProps<"/[locale]/settings">) {
  const [params, t, cookieStore] = await Promise.all([searchParams, getTranslations("settings"), cookies()]);
  const trip = parseTripQuery(params);
  return (
    <>
      <Header trip={trip} back settings={false} />
      <main className={ui.page}>
        <h1 className={ui.title}>{t("title")}</h1>
        <SettingsForm trip={trip} initialCitizenship={parseCitizenship(cookieStore.get(CITIZENSHIP_COOKIE)?.value)} />
      </main>
    </>
  );
}
