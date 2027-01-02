import "server-only";
import { getLocale } from "next-intl/server";
import { cookies } from "next/headers";
import { notFound } from "next/navigation";
import { redirect } from "@/i18n/navigation";
import { getDestinations } from "./api";
import { CITIZENSHIP_COOKIE, parseCitizenship } from "./citizenship";
import { todayInBaku } from "./dates";
import { ANYWHERE, parseTripQuery, toQuery, validateSearch, type RawParams, type TripQuery } from "./search";

type Params = Promise<{ destinationId: string }>;

export async function findDestination(params: Params) {
  const { destinationId } = await params;
  const destinations = await getDestinations(await getLocale());
  return destinations.find((item) => item.id === destinationId) ?? notFound();
}

/** Reads the trip from the URL. A link that is old or edited by hand goes to a page that helps to fix it. */
export async function loadTrip(params: Params, searchParams: Promise<RawParams>) {
  const destination = await findDestination(params);
  const query = { ...parseTripQuery(await searchParams), to: destination.id };
  const errors = validateSearch({
    trip: query,
    destinationIata: destination.iata,
    budget: "",
    today: todayInBaku(),
  });
  const isOnlyTooOld = errors.depart === "dateInPast" && Object.keys(errors).length === 1;
  if (query.depart && query.return && isOnlyTooOld) {
    const pathname = `/trip/${destination.id}/expired`;
    return redirect({ href: { pathname, query: toQuery({ ...query, to: null }) }, locale: await getLocale() });
  }
  if (!query.depart || !query.return || Object.keys(errors).length) {
    return redirect({ href: { pathname: "/", query: toQuery(query) }, locale: await getLocale() });
  }
  return {
    destination,
    query,
    place: { destinationId: destination.id, origin: query.from, departOn: query.depart, returnOn: query.return },
    citizenship: parseCitizenship((await cookies()).get(CITIZENSHIP_COOKIE)?.value),
  };
}

/** For searches without a fixed destination. Dates that no longer work go back to the search form. */
export async function loadDates(searchParams: Promise<RawParams>, form: Pick<TripQuery, "to" | "mode">) {
  const query = { ...parseTripQuery(await searchParams), ...form };
  const errors = validateSearch({
    trip: { ...query, to: ANYWHERE },
    destinationIata: ANYWHERE,
    budget: "",
    today: todayInBaku(),
  });
  if (!query.depart || !query.return || Object.keys(errors).length) {
    return redirect({ href: { pathname: "/", query: toQuery(query) }, locale: await getLocale() });
  }
  return {
    query,
    place: { origin: query.from, departOn: query.depart, returnOn: query.return },
    citizenship: parseCitizenship((await cookies()).get(CITIZENSHIP_COOKIE)?.value),
  };
}
