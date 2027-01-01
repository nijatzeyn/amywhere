"use client";

import { useTranslations } from "next-intl";
import ui from "@/components/ui.module.css";

export default function ErrorPage() {
  const t = useTranslations("failure");
  return (
    <main className={ui.page}>
      <h1 className={ui.title}>{t("title")}</h1>
      <p>{t("hint")}</p>
      <button type="button" className={ui.button} onClick={() => window.location.reload()}>
        {t("retry")}
      </button>
    </main>
  );
}
