import "server-only";
import { cache } from "react";
import * as mock from "./mock";
import * as mockTrip from "./mock-trip";
import type {
  Anywhere,
  BudgetEstimate,
  BudgetRequest,
  Content,
  Destination,
  FlightPrice,
  Locale,
  Maybe,
  Origin,
  Surprise,
  SurpriseRequest,
  TripIdeas,
  Visa,
} from "./types";

export const isMock = process.env.API_MOCK === "1";

async function request<T>(path: string, params: Record<string, string | null> = {}, body?: object): Promise<T> {
  const base = process.env.API_BASE_URL;
  if (!base) throw new Error("Set API_BASE_URL, or API_MOCK=1 for sample data");
  const url = new URL(path, base);
  for (const [key, value] of Object.entries(params)) if (value) url.searchParams.set(key, value);
  const response = await fetch(url, {
    signal: AbortSignal.timeout(15_000),
    ...(body && {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(body),
    }),
  });
  if (!response.ok) throw new Error(`${path} failed with ${response.status}`);
  return response.json() as Promise<T>;
}

export const getDestinations = cache(async (locale: Locale): Promise<Destination[]> =>
  isMock ? mock.destinations(locale) : request("/v1/destinations", { locale }),
);

export const searchOrigins = cache(async (query: string, locale: Locale): Promise<Origin[]> =>
  isMock ? mock.origins(query, locale) : request("/v1/origins", { query, locale }),
);

/** Only a display name depends on this, so a failure must not take the page down. */
export async function getOrigin(iata: string, locale: Locale): Promise<Origin | null> {
  try {
    return (await searchOrigins(iata, locale)).find((origin) => origin.iata === iata) ?? null;
  } catch (error) {
    console.error("Origin failed to load", error);
    return null;
  }
}

export const getTripIdeas = (origin: string, citizenship: string | null): Promise<TripIdeas> =>
  isMock ? Promise.resolve(mock.tripIdeas(origin, citizenship)) : request("/v1/trip-ideas", { origin, citizenship });

export type TripKey = {
  destinationId: string;
  origin: string;
  departOn: string;
  returnOn: string;
  citizenship: string | null;
};

export const getFlightPrice = ({ destinationId, ...params }: TripKey): Promise<FlightPrice> =>
  isMock
    ? Promise.resolve(mockTrip.flightPrice({ destinationId, ...params }))
    : request(`/v1/destinations/${destinationId}/flight-price`, params);

/** Cached per request: the timing warning and the visa section both need it. */
export const getVisa = cache(
  async (destinationId: string, departOn: string, citizenship: string | null, locale: Locale): Promise<Maybe<Visa>> =>
    isMock
      ? mockTrip.slowVisa(destinationId, departOn, citizenship)
      : request(`/v1/destinations/${destinationId}/visa`, { departOn, citizenship, locale }),
);

/** Cached per request: several sections show parts of it. */
export const getContent = cache(
  async (destinationId: string, departOn: string, returnOn: string, locale: Locale): Promise<Content> =>
    isMock
      ? mockTrip.content(destinationId, departOn, locale)
      : request(`/v1/destinations/${destinationId}/content`, { departOn, returnOn, locale }),
);

/** The budget travels in the body only, so it stays out of access logs. */
export const estimateBudget = (input: BudgetRequest): Promise<BudgetEstimate> =>
  isMock ? Promise.resolve(mockTrip.budget(input)) : request("/v1/budget-estimates", {}, input);

export const findSurprise = (input: SurpriseRequest): Promise<Surprise> =>
  isMock ? Promise.resolve(mockTrip.surprise(input)) : request("/v1/surprise", {}, input);

export const getAnywhere = (params: Omit<TripKey, "destinationId">): Promise<Anywhere> =>
  isMock ? Promise.resolve(mockTrip.anywhere(params)) : request("/v1/anywhere", params);
