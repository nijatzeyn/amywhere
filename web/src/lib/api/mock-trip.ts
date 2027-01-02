import { addDays, todayInBaku, tripDays } from "../dates";
import { destinations } from "./mock";
import type {
  Anywhere,
  BudgetEstimate,
  BudgetRequest,
  Content,
  CostComponent,
  CostKind,
  Fare,
  FlightPrice,
  Locale,
  Maybe,
  MoneyRange,
  Place,
  Saving,
  Suggestion,
  Surprise,
  SurpriseRequest,
  Visa,
  WarningLevel,
} from "./types";

/**
 * Invented numbers for development and tests. Cities differ on purpose so that every state
 * is reachable: Rome has no fare for the dates, Brussels neither a fare nor near dates, and
 * the fare source is "down" for Paris.
 */
const NO_FARE = ["rome", "brussels"];
const SCHENGEN = ["DE", "FR", "IT", "BE", "HU", "SK"];

type TripInput = { destinationId: string; departOn: string; returnOn: string; citizenship: string | null };

const azn = (min: number, max = min): MoneyRange => ({ min, max, currency: "AZN" });
const some = <T>(value: T): Maybe<T> => ({ value, reason: null });
const isSchengen = (id: string) =>
  SCHENGEN.includes(destinations("en").find((item) => item.id === id)?.countryCode ?? "");
const daysUntil = (date: string) => tripDays(todayInBaku(), date) - 1;

function warningLevel(destinationId: string, departOn: string): WarningLevel {
  const days = daysUntil(departOn);
  return !isSchengen(destinationId) || days >= 60 ? "none" : days >= 15 ? "yellow" : "red";
}

const fareFor = (departOn: string, returnOn: string, amount: number): Fare => ({
  departOn,
  returnOn,
  price: { amount, currency: "AZN" },
  foundAt: todayInBaku(),
  outboundTransfers: 1,
  returnTransfers: 0,
});

export function flightPrice({ destinationId, departOn, returnOn, citizenship }: TripInput): FlightPrice {
  const deeplink = "https://example.com/tickets";
  if (destinationId === "paris") {
    return { fare: { value: null, reason: "SOURCE_UNAVAILABLE" }, deeplink, alternativeDates: [] };
  }
  if (!NO_FARE.includes(destinationId)) {
    return { fare: some(fareFor(departOn, returnOn, 307)), deeplink, alternativeDates: [] };
  }
  const shifts = destinationId === "rome" ? [3, 7] : [];
  return {
    fare: { value: null, reason: "NO_FARE" },
    deeplink,
    alternativeDates: shifts.map((shift) => ({
      ...fareFor(addDays(departOn, shift), addDays(returnOn, shift), 290 + shift * 10),
      visaWarningLevel: citizenship ? warningLevel(destinationId, addDays(departOn, shift)) : null,
    })),
  };
}

export function visa(destinationId: string, departOn: string, citizenship: string | null): Maybe<Visa> {
  if (!citizenship) return { value: null, reason: "CITIZENSHIP_REQUIRED" };
  const common = {
    applicationOpensAt: null,
    daysLeft: daysUntil(departOn),
    officialUrl: "https://example.com/visa",
    warningLevel: warningLevel(destinationId, departOn),
    sourceUrl: "https://example.com/visa",
    checkedAt: todayInBaku(),
    status: "confirmed" as const,
    isStale: false,
    contentLocale: "az" as const,
  };
  if (!isSchengen(destinationId)) {
    return some({
      ...common,
      requirement: "none",
      type: null,
      applyAt: null,
      applyCountryCode: null,
      appliesInOtherCountry: false,
      processingDays: null,
      fee: null,
      localFee: null,
      serviceFee: null,
      localServiceFee: null,
      allowedStayDays: 90,
      passportValidity: null,
      cutoffDays: 0,
      bufferDays: 0,
      fieldStatuses: [{ field: "passportValidity", status: "missing" }],
      notes: [],
    });
  }
  return some({
    ...common,
    requirement: "visa",
    type: "Nümunə viza növü",
    applyAt: "Nümunə viza mərkəzi, Bakı",
    applyCountryCode: destinationId === "brussels" ? "FR" : "IT",
    appliesInOtherCountry: destinationId === "brussels",
    processingDays: { min: 15, max: 45 },
    fee: { amount: 180, currency: "AZN" },
    localFee: { amount: 90, currency: "EUR" },
    serviceFee: { amount: 50, currency: "AZN" },
    localServiceFee: { amount: 50, currency: "AZN" },
    allowedStayDays: 90,
    passportValidity: "Nümunə tələb",
    cutoffDays: 15,
    bufferDays: 60,
    fieldStatuses: [{ field: "serviceFee", status: "unconfirmed" }],
    notes: ["Nümunə qeyd"],
  });
}

export function content(destinationId: string, departOn: string, locale: Locale): Content {
  const source = {
    sourceUrl: "https://example.com/content",
    checkedAt: todayInBaku(),
    status: "confirmed",
    isStale: false,
    contentLocale: locale,
  } as const;
  const place = (id: string, kind: Place["kind"], rest: Partial<Place>): Place => ({
    id,
    kind,
    name: `Nümunə yer ${id}`,
    description: "Nümunə təsvir.",
    cost: null,
    localCost: null,
    mapUrl: "https://www.google.com/maps/search/?api=1&query=example",
    image: null,
    note: null,
    checkBeforeVisit: false,
    sourceUrl: "https://example.com/place",
    checkedAt: todayInBaku(),
    status: "confirmed",
    isStale: false,
    contentLocale: locale,
    ...rest,
  });
  const collected = destinationId === "venice";
  return {
    events: collected
      ? [
          {
            ...source,
            id: "1",
            name: "Nümunə festival",
            description: "Nümunə təsvir.",
            note: null,
            startsOn: departOn,
            endsOn: addDays(departOn, 9),
            placement: "duringTrip",
            shiftDays: 0,
            dateConfirmed: true,
          },
          {
            ...source,
            id: "2",
            name: "Nümunə konsert",
            description: null,
            note: null,
            startsOn: addDays(departOn, -3),
            endsOn: addDays(departOn, -3),
            placement: "ifYouShift",
            shiftDays: -3,
            dateConfirmed: false,
          },
        ]
      : null,
    risks: collected
      ? [
          {
            ...source,
            id: "1",
            kind: "flood",
            startsOn: null,
            endsOn: null,
            impact: "Nümunə təsir.",
            advice: "Nümunə məsləhət.",
          },
        ]
      : null,
    localFees: collected
      ? [
          {
            ...source,
            id: "1",
            name: "Nümunə vergi",
            reason: "Nümunə səbəb.",
            appliesTo: null,
            obligation: "mandatory",
            amount: azn(40),
            includedInTotal: true,
            basis: { unit: "personNight", rate: 5, currency: "EUR", maxNights: 5, freeBelow: null },
          },
        ]
      : null,
    places: [
      place("1", "famous", { cost: azn(40, 60), localCost: { min: 20, max: 30, currency: "EUR" } }),
      place("2", "famous", { localCost: { min: 0, max: 0, currency: "EUR" }, checkBeforeVisit: true }),
      place("3", "hiddenGem", { localCost: { min: 700, max: 700, currency: "EGP" }, note: "Nümunə qeyd." }),
      place("4", "hiddenGem", {}),
    ],
  };
}

export function budget(input: BudgetRequest): BudgetEstimate {
  const nights = tripDays(input.departOn, input.returnOn) - 1;
  const days = nights + 1;
  const { fare } = flightPrice(input);
  const schengen = isSchengen(input.destinationId);
  const source = { url: "https://example.com/costs", checkedAt: todayInBaku(), status: "unconfirmed" as const };
  const line = (kind: CostKind, range: MoneyRange): CostComponent => ({
    kind,
    range: some(range),
    sources: [source],
    sourcesDiffer: kind === "food",
  });
  const visaKnown = input.citizenship !== null;
  const known = [
    visaKnown
      ? line("visa", schengen ? azn(230) : azn(0))
      : {
          kind: "visa" as const,
          range: { value: null, reason: "CITIZENSHIP_REQUIRED" as const },
          sources: [],
          sourcesDiffer: false,
        },
    ...(schengen ? [line("insurance", azn(15, 30))] : []),
    line("lodging", azn(60 * nights, 150 * nights)),
    line("food", azn(30 * days, 80 * days)),
    line("transport", azn(5 * days, 10 * days)),
  ];
  const ticket = fare.value ? azn(fare.value.price.amount) : null;
  const ranges = [...known.map((item) => item.range.value), ticket].filter((range) => range !== null);
  const total = azn(
    ranges.reduce((sum, range) => sum + range.min, 0),
    ranges.reduce((sum, range) => sum + range.max, 0),
  );
  const amount = input.budget?.amount;
  const price = input.mode === "ticketOnly" ? ticket : total;
  const judged =
    amount !== undefined && (visaKnown || input.mode === "ticketOnly") && ticket !== null && price !== null;
  const wholeTrip = input.mode === "wholeTrip";
  const short = judged && amount < price.max;
  return {
    components: [
      {
        kind: "ticket",
        range: ticket ? some(ticket) : { value: null, reason: fare.reason ?? "NO_FARE" },
        sources: [],
        sourcesDiffer: false,
      },
      ...known,
      { kind: "localFees", range: { value: null, reason: "NO_DATA" }, sources: [], sourcesDiffer: false },
    ],
    total: some(total),
    ticketIncluded: ticket !== null,
    visaCostIncluded: visaKnown,
    visaServiceFeeIncluded: visaKnown && schengen ? true : null,
    insuranceCostIncluded: schengen ? true : null,
    verdict: !judged
      ? null
      : amount >= price.max
        ? "enough"
        : amount >= price.min
          ? "possible_with_savings"
          : "not_enough",
    ticketShortfall: judged && amount < ticket.max ? { amount: ticket.max - amount, currency: "AZN" } : null,
    tripShortfall:
      judged && wholeTrip && amount < total.max ? azn(Math.max(0, total.min - amount), total.max - amount) : null,
    savings: short && wholeTrip ? savings(input, total) : [],
    suggestionsType: short ? "withinReach" : null,
    suggestions: short ? [suggestion(input, amount)] : [],
  };
}

function savings({ departOn, returnOn }: BudgetRequest, { min, max }: MoneyRange): Saving[] {
  const nights = tripDays(departOn, returnOn) - 1;
  const save = (saved: number, changes: Saving["changes"]): Saving => ({
    changes,
    total: azn(Math.max(min - saved, 0), max - saved),
    saved: { amount: saved, currency: "AZN" },
  });
  return [
    save(60, [{ kind: "otherDates", departOn: addDays(departOn, 2), returnOn: addDays(returnOn, 2) }]),
    ...(nights > 1 ? [save(100, [{ kind: "fewerNights", nights: nights - 1 }])] : []),
    save(200, [{ kind: "cheaperStay", lodging: azn(40 * nights) }]),
  ];
}

function suggestion({ departOn, returnOn, mode, destinationId }: BudgetRequest, amount: number): Suggestion {
  const fare = fareFor(departOn, returnOn, 180);
  const total = mode === "ticketOnly" ? azn(180) : azn(amount - 50, amount + 20);
  return {
    destinationId: destinationId === "istanbul" ? "tbilisi" : "istanbul",
    departOn,
    returnOn,
    days: tripDays(departOn, returnOn),
    fare,
    total,
    visaCostIncluded: mode === "wholeTrip",
    visaServiceFeeIncluded: false,
    insuranceCostIncluded: null,
    visa: { requirement: "none", warningLevel: "none" },
    verdict: amount >= total.max ? "enough" : "possible_with_savings",
    shortfall: amount >= total.max ? null : azn(0, total.max - amount),
  };
}

/** Berlin answers late, to show what the page looks like while it waits. */
export async function slowVisa(destinationId: string, departOn: string, citizenship: string | null) {
  if (destinationId === "berlin") await new Promise((resolve) => setTimeout(resolve, 2000));
  return visa(destinationId, departOn, citizenship);
}

/** Under 100 AZN some prices are missing, under 300 nothing fits. */
export function surprise({ budget: { amount }, departOn, days, origin, citizenship }: SurpriseRequest): Surprise {
  if (amount < 100) return { results: [], suggestionsType: null, pricesMissing: true };
  const trip = { departOn, returnOn: addDays(departOn, days - 1), origin, citizenship, mode: "wholeTrip" as const };
  const result = (destinationId: string, max: number) => ({
    ...suggestion({ ...trip, destinationId: "x", budget: null }, amount),
    destinationId,
    total: azn(max - 200, max),
    verdict: amount >= max ? ("enough" as const) : ("not_enough" as const),
    shortfall: amount >= max ? null : azn(Math.max(max - 200 - amount, 0), max - amount),
  });
  return {
    results: [
      { ...result("istanbul", 500), reason: { kind: "event", text: "Nümunə festival" } },
      { ...result("tbilisi", 550), reason: { kind: "price", text: null } },
    ],
    suggestionsType: amount >= 550 ? null : "cheapestOverBudget",
    pricesMissing: false,
  };
}

export function anywhere(params: Omit<TripInput, "destinationId"> & { origin: string }): Anywhere {
  return {
    items: destinations("az").map(({ id }) => {
      const key = { ...params, destinationId: id };
      const { fare } = flightPrice(key);
      const estimate = budget({ ...key, budget: null, mode: "wholeTrip" });
      const rule = visa(id, params.departOn, params.citizenship);
      return {
        destinationId: id,
        fare,
        directFare: fare.value && id !== "venice" ? { ...fare.value, outboundTransfers: 0, returnTransfers: 0 } : null,
        total: fare.value ? estimate.total : { value: null, reason: "NO_FARE" },
        visaCostIncluded: estimate.visaCostIncluded,
        visaServiceFeeIncluded: estimate.visaServiceFeeIncluded,
        insuranceCostIncluded: estimate.insuranceCostIncluded,
        visa: rule,
        isPopular: ["istanbul", "tbilisi"].includes(id),
      };
    }),
    popularitySource: { name: "Nümunə mənbə", url: "https://example.com/popular", checkedAt: todayInBaku() },
  };
}
