import { brand } from "@/lib/brand";
import styles from "./Logo.module.css";

/** Plain text until the logo is approved; this is the only place to change. */
export function Logo() {
  return <span className={styles.logo}>{brand.name}</span>;
}
