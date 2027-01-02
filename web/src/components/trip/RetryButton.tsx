"use client";

import { useTranslations } from "next-intl";
import { useTransition } from "react";
import { useRouter } from "@/i18n/navigation";
import ui from "../ui.module.css";

export function RetryButton() {
  const t = useTranslations("failure");
  const router = useRouter();
  const [pending, startTransition] = useTransition();
  return (
    <button
      type="button"
      className={`${ui.button} ${ui.secondary}`}
      disabled={pending}
      onClick={() => startTransition(() => router.refresh())}
    >
      {t("retry")}
    </button>
  );
}
