import type { Metadata } from "next";
import { getLocale, getTranslations } from "next-intl/server";
import Image from "next/image";
import { Header } from "@/components/Header";
import { ShareActions } from "@/components/trip/ShareActions";
import ui from "@/components/ui.module.css";
import { cardPath, cardSizes, tripPath } from "@/lib/card";
import { getCardContent } from "@/lib/card-content";
import { loadTrip } from "@/lib/load-trip";
import { siteUrl } from "@/lib/site";
import styles from "./page.module.css";

type Props = PageProps<"/[locale]/trip/[destinationId]/share">;

export async function generateMetadata(): Promise<Metadata> {
  return { title: (await getTranslations("share"))("title") };
}

export default async function SharePage({ params, searchParams }: Props) {
  const { destination, query, place } = await loadTrip(params, searchParams);
  const [locale, t, card] = await Promise.all([
    getLocale(),
    getTranslations("share"),
    getCardContent(destination, place),
  ]);
  const image = cardPath(locale, destination.id, query, "story");
  return (
    <>
      <Header trip={query} back={`/trip/${destination.id}`} />
      <main className={ui.page}>
        <h1 className={ui.title}>{t("title")}</h1>
        <div className={styles.layout}>
          <Image
            src={image}
            {...cardSizes.story}
            unoptimized
            loading="eager"
            className={styles.card}
            alt={[card.title, card.dates, card.price, card.note, ...card.points].filter(Boolean).join(". ")}
          />
          <div className={ui.stack}>
            <p>{t("privacy")}</p>
            <ShareActions
              title={card.title}
              url={new URL(tripPath(locale, destination.id, query), siteUrl()).href}
              image={image}
              fileName={`amywhere-${destination.id}.png`}
            />
          </div>
        </div>
      </main>
    </>
  );
}
