import { useTranslations } from "next-intl";
import { Header } from "@/components/Header";
import ui from "@/components/ui.module.css";
import { Link } from "@/i18n/navigation";
import { parseTripQuery } from "@/lib/search";

export default function NotFound() {
  const t = useTranslations("notFound");
  return (
    <>
      <Header trip={parseTripQuery({})} />
      <main className={ui.page}>
        <h1 className={ui.title}>{t("title")}</h1>
        <Link href="/" className={ui.button}>
          {t("action")}
        </Link>
      </main>
    </>
  );
}
