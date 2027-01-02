"use server";

import { cookies } from "next/headers";
import { estimateBudget } from "@/lib/api";
import type { BudgetEstimate, BudgetMode } from "@/lib/api/types";
import { CITIZENSHIP_COOKIE, parseCitizenship } from "@/lib/citizenship";
import { parseTripQuery } from "@/lib/search";

export type BudgetAnswer = Pick<BudgetEstimate, "verdict" | "ticketShortfall" | "tripShortfall">;

type Input = { destinationId: string; origin: string; departOn: string; returnOn: string; amount: number; mode: BudgetMode };

/** Posted in the request body, never in a URL. Returns null when the budget cannot be checked. */
export async function checkBudget(input: Input): Promise<BudgetAnswer | null> {
  const trip = parseTripQuery({
    from: input.origin,
    to: input.destinationId,
    depart: input.departOn,
    return: input.returnOn,
  });
  const amount = Number(input.amount);
  if (!trip.to || !trip.depart || !trip.return || !Number.isInteger(amount) || amount <= 0) return null;
  try {
    const { verdict, ticketShortfall, tripShortfall } = await estimateBudget({
      destinationId: trip.to,
      origin: trip.from,
      departOn: trip.depart,
      returnOn: trip.return,
      budget: { amount, currency: "AZN" },
      mode: input.mode === "ticketOnly" ? "ticketOnly" : "wholeTrip",
      citizenship: parseCitizenship((await cookies()).get(CITIZENSHIP_COOKIE)?.value),
    });
    return { verdict, ticketShortfall, tripShortfall };
  } catch (error) {
    console.error("Budget check failed", error);
    return null;
  }
}
