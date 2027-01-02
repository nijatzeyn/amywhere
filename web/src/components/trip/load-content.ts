import "server-only";
import { getLocale } from "next-intl/server";
import { getContent, type TripKey } from "@/lib/api";
import type { Content } from "@/lib/api/types";

/** null when the source is down; the page shows the rest. */
export async function loadContent(trip: TripKey): Promise<Content | null> {
  try {
    return await getContent(trip.destinationId, trip.departOn, trip.returnOn, await getLocale());
  } catch (error) {
    console.error("City content failed to load", error);
    return null;
  }
}
