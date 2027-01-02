import type { CSSProperties } from "react";

const landscapes: Record<string, "sea" | "mountain" | "desert"> = {
  istanbul: "sea",
  dubai: "sea",
  venice: "sea",
  tbilisi: "mountain",
  bratislava: "mountain",
  cairo: "desert",
};

/** Our own drawing, shown until there are licensed photos. */
export const landscapePath = (destinationId: string) => `/landscapes/${landscapes[destinationId] ?? "city"}.svg`;

export const landscapeStyle = (destinationId: string) =>
  ({ "--landscape": `url(${landscapePath(destinationId)})` }) as CSSProperties;
