import type { ReactNode } from "react";
import { useTranslations } from "next-intl";
import { SectionState } from "./SectionState";
import styles from "./trip.module.css";

type Props<T> = {
  id: string;
  title: string;
  /** undefined: failed to load; null: not collected yet; empty: there is none. */
  items: T[] | null | undefined;
  none: string;
  children: (item: T) => ReactNode;
};

export function ContentSection<T>({ id, title, items, none, children }: Props<T>) {
  const t = useTranslations("trip");
  return (
    <section id={id} className={styles.section} aria-labelledby={`${id}-title`}>
      <h2 id={`${id}-title`} className={styles.title}>
        {title}
      </h2>
      {items === undefined && <SectionState failed />}
      {items === null && <p>{t("notCollected")}</p>}
      {items?.length === 0 && <p>{none}</p>}
      {items && items.length > 0 && <ul className={styles.grid}>{items.map(children)}</ul>}
    </section>
  );
}
