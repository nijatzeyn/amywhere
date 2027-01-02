import { isIsoDate, lastDepartureDay, MAX_TRIP_DAYS, tripDays, type IsoDate } from "./dates";

export const DEFAULT_ORIGIN = "BAK";

/** Shareable part of a search. The budget is deliberately absent: it must never reach a URL. */
export type TripQuery = {
  from: string;
  to: string | null;
  depart: IsoDate | null;
  return: IsoDate | null;
  /** The search where we choose the destination. */
  mode?: "surprise";
};

/** Value of `to` when the person is open to every city. */
export const ANYWHERE = "anywhere";

export type RawParams = Record<string, string | string[] | undefined>;

export function parseTripQuery(params: RawParams): TripQuery {
  const text = (key: string) => {
    const value = params[key];
    return typeof value === "string" ? value : null;
  };
  const from = text("from")?.toUpperCase();
  const to = text("to");
  const depart = text("depart");
  const back = text("return");
  return {
    from: from && /^[A-Z]{3}$/.test(from) ? from : DEFAULT_ORIGIN,
    to: to && /^[a-z0-9-]{1,40}$/.test(to) ? to : null,
    depart: isIsoDate(depart) ? depart : null,
    return: isIsoDate(back) ? back : null,
    ...(text("mode") === "surprise" && { mode: "surprise" }),
  };
}

/** Plain object for `<Link href={{ query }}>`; empty values are left out. */
export function toQuery(trip: TripQuery): Record<string, string> {
  return Object.fromEntries(Object.entries(trip).filter((entry): entry is [string, string] => Boolean(entry[1])));
}

export type BudgetInput = { ok: true; amount: number | null } | { ok: false };

/** Empty is valid: the budget is optional. Like the API, only whole manats are accepted. */
export function parseBudget(input: string): BudgetInput {
  const text = input.replace(/\s/g, "").replace(",", ".");
  if (!text) return { ok: true, amount: null };
  if (!/^\d{1,7}(\.0{1,2})?$/.test(text)) return { ok: false };
  const amount = Number(text);
  return amount > 0 ? { ok: true, amount } : { ok: false };
}

export type DateError = "dateRequired" | "dateInPast" | "dateTooFar" | "returnBeforeDeparture" | "tripTooLong";
export type FieldErrors = {
  to?: "destinationRequired" | "sameCity";
  depart?: DateError;
  return?: DateError;
  budget?: "budgetInvalid" | "budgetRequired";
  citizenship?: "citizenshipRequired";
};

export function validateSearch(input: {
  trip: TripQuery;
  destinationIata: string | null;
  budget: string;
  today: IsoDate;
}): FieldErrors {
  const { trip, today } = input;
  const errors: FieldErrors = {};

  if (!trip.to || !input.destinationIata) errors.to = "destinationRequired";
  else if (input.destinationIata === trip.from) errors.to = "sameCity";

  if (!trip.depart) errors.depart = "dateRequired";
  else if (trip.depart < today) errors.depart = "dateInPast";
  else if (trip.depart > lastDepartureDay(today)) errors.depart = "dateTooFar";

  if (!trip.return) errors.return = "dateRequired";
  else if (trip.depart && trip.return < trip.depart) errors.return = "returnBeforeDeparture";
  else if (trip.depart && tripDays(trip.depart, trip.return) > MAX_TRIP_DAYS) errors.return = "tripTooLong";

  if (!parseBudget(input.budget).ok) errors.budget = "budgetInvalid";
  return errors;
}

export const parseSearchText = (params: RawParams) =>
  typeof params.q === "string" ? params.q.trim().slice(0, 60) : "";

/** Lower-case without diacritics, so "baki" finds "Bakı". */
const fold = (text: string) =>
  text.toLowerCase().normalize("NFD").replace(/\p{M}/gu, "").replace(/ı/g, "i").replace(/ə/g, "e");

export const matchesName = (search: string, names: string[]) =>
  names.some((name) => fold(name).startsWith(fold(search)));
