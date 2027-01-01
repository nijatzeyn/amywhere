import createMiddleware from "next-intl/middleware";
import { NextResponse, type NextRequest } from "next/server";
import { routing } from "./i18n/routing";
import { isComingSoon } from "./lib/site";

const withLocale = createMiddleware(routing);

export default function proxy(request: NextRequest) {
  const [locale = "", ...rest] = request.nextUrl.pathname.split("/").filter(Boolean);
  const known = routing.locales.some((item) => item === locale);
  // Until launch the home page is a placeholder and nothing else is reachable.
  if (isComingSoon() && known && rest.length) return NextResponse.redirect(new URL(`/${locale}`, request.url));
  return withLocale(request);
}

export const config = { matcher: "/((?!api|_next|.*\\..*).*)" };
