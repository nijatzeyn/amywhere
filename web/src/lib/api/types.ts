/**
 * Subset of the v1 API contract draft used by the screens built so far.
 * To be replaced by types generated from the backend's OpenAPI file.
 */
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

export type VisaRequirement = "none" | "eVisa" | "visa";

export type TripSummary = {
  destinationId: string;
  departOn: string;
  returnOn: string;
  days: number;
  fare: Fare;
  total: MoneyRange;
  visaCostIncluded: boolean;
  /** null when insurance is not mandatory. */
  insuranceCostIncluded: boolean | null;
  visa: { requirement: VisaRequirement; warningLevel: "none" | "yellow" } | null;
};

export type TripIdeas = { originSupported: boolean; ideas: TripSummary[] };
