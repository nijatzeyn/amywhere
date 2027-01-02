"use client";

import { useEffect, useState } from "react";
import type { TripKey } from "@/lib/api";
import type { BudgetEstimate } from "@/lib/api/types";
import { useBudgetDraft } from "@/lib/budget-draft";
import { parseBudget } from "@/lib/search";
import { checkBudget } from "./budget-action";

export type Place = Omit<TripKey, "citizenship">;

/**
 * Compares the trip with the budget kept in this browser tab.
 * `estimate` is undefined while loading and null when the check failed.
 */
export function useBudget({ destinationId, origin, departOn, returnOn }: Place) {
  const draft = useBudgetDraft();
  const parsed = parseBudget(draft.amount);
  const amount = parsed.ok ? parsed.amount : null;
  const { mode } = draft;
  const [estimate, setEstimate] = useState<BudgetEstimate | null | undefined>(undefined);

  useEffect(() => {
    if (!amount) return;
    let current = true;
    checkBudget({ destinationId, origin, departOn, returnOn, amount, mode })
      .catch(() => null)
      .then((result) => current && setEstimate(result));
    return () => {
      current = false;
    };
  }, [destinationId, origin, departOn, returnOn, amount, mode]);

  return { amount, mode, estimate };
}
