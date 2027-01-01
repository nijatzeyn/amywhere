/** Public address of the site. Never hard-code the domain: it may change. */
export const siteUrl = () => new URL(process.env.SITE_URL || "http://localhost:3000");

export const isComingSoon = () => process.env.COMING_SOON === "1";
