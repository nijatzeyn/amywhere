// Name and slogan live here only, so a rebrand is a one-file change.
export const brand = {
  name: "Amywhere",
  slogan: "Find Your Own Way.",
} as const;

export const shareImage = {
  url: "/share.png",
  width: 1200,
  height: 630,
  alt: `${brand.name}: ${brand.slogan}`,
};
