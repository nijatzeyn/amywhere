import type { Locale } from "next-intl";
import { toQuery, type TripQuery } from "./search";

export const cardSizes = { story: { width: 1080, height: 1920 }, link: { width: 1200, height: 630 } } as const;
export type CardSize = keyof typeof cardSizes;

const withTrip = (path: string, query: TripQuery, extra?: Record<string, string>) =>
  `${path}?${new URLSearchParams({ ...toQuery({ ...query, to: null }), ...extra })}`;

/** Neither address carries the budget or the citizenship. */
export const tripPath = (locale: Locale, destinationId: string, query: TripQuery) =>
  withTrip(`/${locale}/trip/${destinationId}`, query);

export const cardPath = (locale: Locale, destinationId: string, query: TripQuery, size: CardSize) =>
  withTrip(`/${locale}/trip/${destinationId}/card`, query, { size });
