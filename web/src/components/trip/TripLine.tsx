import { getLocale, getTranslations } from "next-intl/server";
import { getOrigin, isMock } from "@/lib/api";
import { formatRange } from "@/lib/date-format";
import { tripDays } from "@/lib/dates";
import ui from "../ui.module.css";
import type { Place } from "./use-budget";

/** Dates, length and origin of the trip. */
export async function TripLine({ place }: { place: Omit<Place, "destinationId"> }) {
  const locale = await getLocale();
  const [t, origin] = await Promise.all([getTranslations("trip"), getOrigin(place.origin, locale)]);
  return (
    <>
      <p>
        {t("summary", {
          range: formatRange(place.departOn, place.returnOn, locale),
          days: tripDays(place.departOn, place.returnOn),
          city: origin?.city ?? place.origin,
        })}
      </p>
      {isMock && <p className={ui.hint}>{t("sample")}</p>}
    </>
  );
}
