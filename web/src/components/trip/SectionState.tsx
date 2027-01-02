import { useTranslations } from "next-intl";
import ui from "../ui.module.css";
import styles from "./trip.module.css";

/** Stands in for a card that is still loading or could not be loaded. */
export function SectionState({ failed = false }: { failed?: boolean }) {
  const t = useTranslations("trip");
  return (
    <div className={styles.card}>
      <p className={ui.hint}>{t(failed ? "sectionFailed" : "loading")}</p>
    </div>
  );
}
