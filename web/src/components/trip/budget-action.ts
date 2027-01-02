"use server";

import { cookies } from "next/headers";
import { getLocale } from "next-intl/server";
import { estimateBudget, findSurprise } from "@/lib/api";
import type { BudgetEstimate, BudgetMode, Surprise } from "@/lib/api/types";
import { CITIZENSHIP_COOKIE, parseCitizenship } from "@/lib/citizenship";
import { tripDays } from "@/lib/dates";
import { parseTripQuery } from "@/lib/search";

type Input = {
  destinationId: string;
  origin: string;
  departOn: string;
  returnOn: string;
  amount: number;
  mode: BudgetMode;
};

/** Posted in the request body, never in a URL. Returns null when the budget cannot be checked. */
export async function checkBudget(input: Input): Promise<BudgetEstimate | null> {
  const trip = parseTripQuery({
    from: input.origin,
    to: input.destinationId,
    depart: input.departOn,
    return: input.returnOn,
  });
  const amount = Number(input.amount);
  if (!trip.to || !trip.depart || !trip.return || !Number.isInteger(amount) || amount <= 0) return null;
  try {
    return await estimateBudget({
      destinationId: trip.to,
      origin: trip.from,
      departOn: trip.depart,
      returnOn: trip.return,
      budget: { amount, currency: "AZN" },
      mode: input.mode === "ticketOnly" ? "ticketOnly" : "wholeTrip",
      citizenship: parseCitizenship((await cookies()).get(CITIZENSHIP_COOKIE)?.value),
    });
  } catch (error) {
    console.error("Budget check failed", error);
    return null;
  }
}

/** Returns null when the search failed. */
export async function searchSurprise(input: Omit<Input, "destinationId" | "mode">): Promise<Surprise | null> {
  const trip = parseTripQuery({ from: input.origin, depart: input.departOn, return: input.returnOn });
  const citizenship = parseCitizenship((await cookies()).get(CITIZENSHIP_COOKIE)?.value);
  const amount = Number(input.amount);
  if (!trip.depart || !trip.return || !citizenship || !Number.isInteger(amount) || amount <= 0) return null;
  try {
    return await findSurprise({
      origin: trip.from,
      budget: { amount, currency: "AZN" },
      days: tripDays(trip.depart, trip.return),
      departOn: trip.depart,
      citizenship,
      locale: await getLocale(),
    });
  } catch (error) {
    console.error("Surprise search failed", error);
    return null;
  }
}
