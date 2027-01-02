import type { ReactNode } from "react";
import styles from "./trip.module.css";

type Props = { label: string; note?: string | null; total?: boolean; lang?: string; children: ReactNode };

/** One line of a `<dl>`. */
export function Row({ label, note, total = false, lang, children }: Props) {
  return (
    <div className={`${styles.row} ${total ? styles.total : ""}`}>
      <dt>{label}</dt>
      <dd>
        <span lang={lang}>{children}</span>
        {note && <small>{note}</small>}
      </dd>
    </div>
  );
}
