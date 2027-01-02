/** Responses of the Amywhere API, as defined by the response records in `backend`. */
import type { Locale } from "next-intl";

export type { Locale };
export type Money = { amount: number; currency: "AZN" };
export type MoneyRange = { min: number; max: number; currency: "AZN" };

export type Image = {
  url: string;
  width: number;
  height: number;
  author: string;
  sourceUrl: string;
  license: string;
};

export type Destination = {
  id: string;
  countryCode: string;
  iata: string;
  city: string;
  country: string;
  image: Image | null;
};

export type Origin = {
  iata: string;
  city: string;
  countryCode: string;
  country: string;
  nameLocale: Locale;
};

export type Fare = {
  departOn: string;
  returnOn: string;
  price: Money;
  foundAt: string;
  outboundTransfers: number;
  returnTransfers: number;
};

export type Missing =
  "NO_FARE" | "NO_DATA" | "NOT_VERIFIED" | "CITIZENSHIP_REQUIRED" | "CITIZENSHIP_UNSUPPORTED" | "SOURCE_UNAVAILABLE";

/** A value, or the reason why there is none. */
export type Maybe<T> = { value: T; reason: null } | { value: null; reason: Missing };

export type WarningLevel = "none" | "yellow" | "red";
export type SourceStatus = "confirmed" | "unconfirmed" | "conflicting";
export type VisaRequirement = "none" | "eVisa" | "visa";

export type AlternativeFare = Fare & { visaWarningLevel?: WarningLevel | null };

export type FlightPrice = { fare: Maybe<Fare>; deeplink: string; alternativeDates: AlternativeFare[] };

/** Amount as the source states it, in its own currency. */
export type LocalMoney = { amount: number; currency: string };

export type VisaField =
  | "fee"
  | "serviceFee"
  | "processingDays"
  | "applyAt"
  | "allowedStayDays"
  | "passportValidity"
  | "applicationOpensAt"
  | "insurance"
  | "notes";

export type Visa = {
  requirement: VisaRequirement;
  type: string | null;
  applyAt: string | null;
  applyCountryCode: string | null;
  appliesInOtherCountry: boolean;
  processingDays: { min: number; max: number } | null;
  /** The fee in manats; null without a recent exchange rate. */
  fee: Money | null;
  localFee: LocalMoney | null;
  serviceFee: Money | null;
  localServiceFee: LocalMoney | null;
  allowedStayDays: number | null;
  passportValidity: string | null;
  officialUrl: string;
  applicationOpensAt: string | null;
  daysLeft: number;
  cutoffDays: number;
  bufferDays: number;
  /** Only the fields that are less certain than the rule itself. */
  fieldStatuses: { field: VisaField; status: "conflicting" | "unconfirmed" | "missing" }[];
  notes: string[];
  warningLevel: WarningLevel;
  sourceUrl: string;
  checkedAt: string;
  status: SourceStatus;
  isStale: boolean;
  contentLocale: Locale;
};

export type SourceInfo = {
  sourceUrl: string;
  checkedAt: string;
  status: SourceStatus;
  isStale: boolean;
  contentLocale: Locale;
};

export type Place = {
  id: string;
  kind: "famous" | "hiddenGem";
  name: string;
  description: string;
  cost: MoneyRange | null;
  /** null: the price is unknown; 0-0: free entry. */
  localCost: { min: number; max: number; currency: string } | null;
  mapUrl: string;
  image: Image | null;
  note: string | null;
  checkBeforeVisit: boolean;
} & SourceInfo;

export type TripEvent = {
  id: string;
  name: string;
  description: string | null;
  note: string | null;
  startsOn: string;
  endsOn: string;
  placement: "duringTrip" | "ifYouShift";
  /** Negative if the event is before the trip. */
  shiftDays: number;
  dateConfirmed: boolean;
} & SourceInfo;

export type Risk = {
  id: string;
  kind: "flood" | "heavyRain" | "crowds" | "closure" | "other";
  startsOn: string | null;
  endsOn: string | null;
  impact: string;
  advice: string;
} & SourceInfo;

/** `amount` is for the whole trip of one person; null for a share of the lodging price or an unknown rate. */
export type LocalFee = {
  id: string;
  name: string;
  reason: string | null;
  appliesTo: string | null;
  obligation: "mandatory" | "optional";
  amount: MoneyRange | null;
  includedInTotal: boolean;
  /** `rate` is a percentage for `lodgingPercent`. */
  basis: {
    unit: "personNight" | "roomNight" | "lodgingPercent" | "oneOff";
    rate: number | null;
    currency: string | null;
    maxNights: number | null;
    freeBelow: number | null;
  };
} & SourceInfo;

/** null: nobody has collected this for the city yet; an empty list: there is none. */
export type Content = {
  events: TripEvent[] | null;
  risks: Risk[] | null;
  places: Place[];
  localFees: LocalFee[] | null;
};

export type BudgetMode = "wholeTrip" | "ticketOnly";

export type BudgetRequest = {
  origin: string;
  destinationId: string;
  departOn: string;
  returnOn: string;
  budget: Money | null;
  mode: BudgetMode;
  citizenship: string | null;
};

export type CostKind = "ticket" | "visa" | "insurance" | "lodging" | "food" | "transport" | "localFees";

export type CostComponent = {
  kind: CostKind;
  range: Maybe<MoneyRange>;
  sources: { url: string; checkedAt: string; status: SourceStatus }[];
  sourcesDiffer: boolean;
};

export type Verdict = "enough" | "possible_with_savings" | "not_enough";

/** With `fewerNights` and `otherDates` together, the dates already include the shorter stay. */
export type SavingChange =
  | { kind: "otherDates"; departOn: string; returnOn: string }
  | { kind: "fewerNights"; nights: number }
  | { kind: "cheaperStay"; lodging: MoneyRange };

export type Saving = { changes: SavingChange[]; total: MoneyRange; saved: Money };

/** In ticket-only mode `total` is the ticket price. */
export type Suggestion = Omit<TripSummary, "visa"> & {
  visa: { requirement: VisaRequirement; warningLevel: WarningLevel };
  verdict: Verdict;
  shortfall: MoneyRange | null;
};

export type BudgetEstimate = {
  components: CostComponent[];
  total: Maybe<MoneyRange>;
  ticketIncluded: boolean;
  visaCostIncluded: boolean;
  /** null when there is no service fee, or the visa cost is not in the total. */
  visaServiceFeeIncluded: boolean | null;
  /** null when insurance is not mandatory. */
  insuranceCostIncluded: boolean | null;
  verdict: Verdict | null;
  ticketShortfall: Money | null;
  tripShortfall: MoneyRange | null;
  savings: Saving[];
  suggestionsType: "withinReach" | "cheapestOverBudget" | null;
  suggestions: Suggestion[];
};

export type TripSummary = {
  destinationId: string;
  departOn: string;
  returnOn: string;
  days: number;
  fare: Fare;
  total: MoneyRange;
  visaCostIncluded: boolean;
  /** null when insurance is not mandatory. */
  visaServiceFeeIncluded: boolean | null;
  insuranceCostIncluded: boolean | null;
  visa: { requirement: VisaRequirement; warningLevel: "none" | "yellow" } | null;
};

export type TripIdeas = { originSupported: boolean; ideas: TripSummary[] };

export type SurpriseRequest = {
  origin: string;
  budget: Money;
  days: number;
  departOn: string;
  citizenship: string;
  locale: Locale;
};

/** `text` is the name of the event. */
export type SurpriseReason = { kind: "event"; text: string } | { kind: "price"; text: null };

/** `suggestionsType` is null if the results fit the budget. */
export type Surprise = {
  results: (Suggestion & { reason: SurpriseReason })[];
  suggestionsType: BudgetEstimate["suggestionsType"];
  /** Some prices could not be loaded, so an empty list does not prove that nothing fits. */
  pricesMissing: boolean;
};

export type AnywhereItem = {
  destinationId: string;
  fare: Maybe<Fare>;
  /** null if there is no flight without transfers. */
  directFare: Fare | null;
  /** Uses `fare`. */
  total: Maybe<MoneyRange>;
  visaCostIncluded: boolean;
  visaServiceFeeIncluded: boolean | null;
  insuranceCostIncluded: boolean | null;
  visa: Maybe<{ requirement: VisaRequirement; status: SourceStatus; warningLevel: WarningLevel }>;
  isPopular: boolean | null;
};

export type Anywhere = {
  items: AnywhereItem[];
  popularitySource: { name: string; url: string; checkedAt: string } | null;
};
