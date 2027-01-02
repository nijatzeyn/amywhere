import { getLocale, getTranslations } from "next-intl/server";
import { Link } from "@/i18n/navigation";
import { getTripIdeas, isMock } from "@/lib/api";
import type { Destination, TripIdeas as Ideas } from "@/lib/api/types";
import { formatRange } from "@/lib/date-format";
import { landscapeStyle } from "@/lib/landscape";
import styles from "./TripIdeas.module.css";
import ui from "./ui.module.css";

type Props = { origin: string; originCity: string; citizenship: string | null; destinations: Destination[] };

/** Optional section: when ideas are unsupported or fail to load, the search above still works. */
export async function TripIdeas({ origin, originCity, citizenship, destinations }: Props) {
  const locale = await getLocale();
  let result: Ideas;
  try {
    result = await getTripIdeas(origin, citizenship);
  } catch (error) {
    console.error("Trip ideas failed to load", error);
    return null;
  }
  const ideas = result.ideas.flatMap((idea) => {
    const destination = destinations.find((item) => item.id === idea.destinationId);
    return destination ? [{ ...idea, destination }] : [];
  });
  if (!result.originSupported || !ideas.length) return null;

  const t = await getTranslations("ideas");
  const tVisa = await getTranslations("visa");
  return (
    <section className={styles.section} aria-labelledby="ideas-title">
      <div>
        <h2 id="ideas-title" className={styles.title}>
          {t("title")}
        </h2>
        <p className={ui.hint}>{t("subtitle", { city: originCity })}</p>
        {isMock && <p className={ui.hint}>{t("sample")}</p>}
      </div>
      <ul className={styles.grid}>
        {ideas.map(
          ({ destination, departOn, returnOn, days, total, visa, visaCostIncluded, insuranceCostIncluded }) => (
            <li key={destination.id}>
              <Link
                href={{
                  pathname: `/trip/${destination.id}`,
                  query: { from: origin, depart: departOn, return: returnOn },
                }}
                className={styles.card}
              >
                <span className={styles.image} style={landscapeStyle(destination.id)} />
                <div className={styles.body}>
                  <h3>
                    {destination.city}, {destination.country}
                  </h3>
                  <p className={ui.hint}>{t("dates", { range: formatRange(departOn, returnOn, locale), days })}</p>
                  <p className={styles.total}>{t("total", { min: total.min, max: total.max })}</p>
                  {visa && <p className={ui.hint}>{tVisa(visa.requirement)}</p>}
                  {!visaCostIncluded && <p className={ui.hint}>{t("visaNotIncluded")}</p>}
                  {insuranceCostIncluded === false && <p className={ui.hint}>{t("insuranceNotIncluded")}</p>}
                  {visa?.warningLevel === "yellow" && <p className={styles.warning}>{tVisa("tight")}</p>}
                </div>
              </Link>
            </li>
          ),
        )}
      </ul>
    </section>
  );
}
