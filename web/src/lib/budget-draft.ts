import { useSyncExternalStore } from "react";

/**
 * Budget stays in this browser tab (sessionStorage) so it survives the picker
 * screens and a language change without ever appearing in a URL or cookie.
 */
export type BudgetDraft = { amount: string; mode: "wholeTrip" | "ticketOnly" };

const KEY = "amywhere.budget";
const EMPTY: BudgetDraft = { amount: "", mode: "wholeTrip" };

let draft: BudgetDraft | null = null;
const listeners = new Set<() => void>();

function read(): BudgetDraft {
  if (draft) return draft;
  try {
    const stored = JSON.parse(sessionStorage.getItem(KEY) ?? "null");
    draft = {
      amount: typeof stored?.amount === "string" ? stored.amount : "",
      mode: stored?.mode === "ticketOnly" ? "ticketOnly" : "wholeTrip",
    };
  } catch {
    draft = EMPTY;
  }
  return draft;
}

export function setBudgetDraft(next: BudgetDraft) {
  draft = next;
  try {
    sessionStorage.setItem(KEY, JSON.stringify(next));
  } catch {
    // Storage can be blocked; the in-memory copy still works.
  }
  listeners.forEach((listener) => listener());
}

const subscribe = (listener: () => void) => {
  listeners.add(listener);
  return () => void listeners.delete(listener);
};

export const useBudgetDraft = () => useSyncExternalStore(subscribe, read, () => EMPTY);
