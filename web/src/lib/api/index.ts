import "server-only";
import { cache } from "react";
import * as mock from "./mock";
import type { Destination, Locale, Origin, TripIdeas } from "./types";

export const isMock = process.env.API_MOCK === "1";

async function get<T>(path: string, params: Record<string, string | null>): Promise<T> {
  const base = process.env.API_BASE_URL;
  if (!base) throw new Error("Set API_BASE_URL, or API_MOCK=1 for sample data");
  const url = new URL(path, base);
  for (const [key, value] of Object.entries(params)) if (value) url.searchParams.set(key, value);
  const response = await fetch(url, { signal: AbortSignal.timeout(8000) });
  if (!response.ok) throw new Error(`GET ${path} failed with ${response.status}`);
  return response.json() as Promise<T>;
}

export const getDestinations = cache(
  async (locale: Locale): Promise<Destination[]> =>
    isMock ? mock.destinations(locale) : get("/v1/destinations", { locale }),
);

export const searchOrigins = cache(
  async (query: string, locale: Locale): Promise<Origin[]> =>
    isMock ? mock.origins(query, locale) : get("/v1/origins", { query, locale }),
);

export async function getOrigin(iata: string, locale: Locale): Promise<Origin | null> {
  return (await searchOrigins(iata, locale)).find((origin) => origin.iata === iata) ?? null;
}

export const getTripIdeas = (origin: string, locale: Locale, citizenship: string | null): Promise<TripIdeas> =>
  isMock
    ? Promise.resolve(mock.tripIdeas(origin, citizenship))
    : get("/v1/trip-ideas", { origin, locale, citizenship });
