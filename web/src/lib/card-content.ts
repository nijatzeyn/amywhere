import "server-only";
import { getLocale, getTranslations } from "next-intl/server";
import { getFlightPrice, getOrigin, isMock, type TripKey } from "./api";
import type { Destination, Fare } from "./api/types";
import { formatLong, formatRange } from "./date-format";
import { tripDays } from "./dates";

/** Texts of the shared card. Visa rules are left out: they differ for the person who receives it. */
export async function getCardContent(destination: Destination, place: Omit<TripKey, "citizenship">) {
  const locale = await getLocale();
  const [t, tIdeas, origin, fare] = await Promise.all([
    getTranslations("share"),
    getTranslations("ideas"),
    getOrigin(place.origin, locale),
    getFlightPrice({ ...place, citizenship: null }).then(
      (result): Fare | null => result.fare.value,
      () => null,
    ),
  ]);
  return {
    title: `${destination.city}, ${destination.country}`,
    dates: tIdeas("dates", {
      range: formatRange(place.departOn, place.returnOn, locale),
      days: tripDays(place.departOn, place.returnOn),
    }),
    price: fare ? t("ticket", { amount: fare.price.amount }) : t("noFare"),
    note: isMock ? t("sample") : fare && t("fareNote", { date: formatLong(fare.foundAt, locale) }),
    points: [
      t("from", { city: origin?.city ?? place.origin }),
      ...(fare && fare.outboundTransfers + fare.returnTransfers === 0 ? [t("direct")] : []),
    ],
  };
}
