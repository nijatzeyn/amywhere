import type { ReactNode } from "react";
import { useLocale, useTranslations } from "next-intl";
import { formatLong } from "@/lib/date-format";
import ui from "../ui.module.css";
import styles from "./trip.module.css";

type Props = { url: string; checkedAt: string; isStale: boolean; status?: string; children?: ReactNode };

/** Every fact shows where it comes from and when it was last checked. */
export function SourceLine({ url, checkedAt, isStale, status, children }: Props) {
  const t = useTranslations("trip");
  const locale = useLocale();
  return (
    <>
      <p className={ui.hint}>
        {status} {t("checked", { date: formatLong(checkedAt, locale) })} {isStale && t("stale")}
      </p>
      <div className={styles.links}>
        {children}
        <a href={url} target="_blank" rel="noopener">
          {t("source")}
        </a>
      </div>
    </>
  );
}
