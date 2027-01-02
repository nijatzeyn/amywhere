import { useLocale, useTranslations } from "next-intl";
import { Link } from "@/i18n/navigation";
import { brand } from "@/lib/brand";
import { toQuery, type TripQuery } from "@/lib/search";
import { Icon } from "./Icon";
import { Logo } from "./Logo";
import styles from "./Header.module.css";

/** `back` is the path to return to; `true` means the search. */
type Props = { trip: TripQuery; back?: boolean | string; overlay?: boolean; settings?: boolean };

export function Header({ trip, back = false, overlay = false, settings = true }: Props) {
  const t = useTranslations("common");
  const code = useLocale().toUpperCase();
  const query = toQuery(trip);
  return (
    <header className={`${styles.header} ${overlay ? styles.overlay : ""}`}>
      {back ? (
        <Link href={{ pathname: typeof back === "string" ? back : "/", query }} className={styles.chip}>
          <Icon name="back" size={18} />
          {t("back")}
        </Link>
      ) : (
        <Link href="/" className={styles.brand} aria-label={t("home", { brand: brand.name })}>
          <Logo />
        </Link>
      )}
      {settings && (
        <Link href={{ pathname: "/settings", query }} className={styles.chip} aria-label={t("settings", { code })}>
          {code}
        </Link>
      )}
    </header>
  );
}
