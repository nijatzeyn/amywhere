import { readFile } from "node:fs/promises";
import { join } from "node:path";
import { getLocale } from "next-intl/server";
import { ImageResponse } from "next/og";
import type { NextRequest } from "next/server";
import { create } from "qrcode";
import { brand } from "@/lib/brand";
import { cardSizes, tripPath } from "@/lib/card";
import { getCardContent } from "@/lib/card-content";
import { landscapePath } from "@/lib/landscape";
import { loadTrip } from "@/lib/load-trip";
import { siteUrl } from "@/lib/site";

const ink = "#0b1437";
const muted = "#4a5578";

const loadFonts = () =>
  Promise.all(
    (["400", "700"] as const).flatMap((weight) =>
      ["latin", "latin-ext", "cyrillic"].map(async (subset) => ({
        // Names must differ, otherwise one subset replaces another.
        name: `Onest ${subset}`,
        weight: Number(weight) as 400 | 700,
        data: await readFile(
          join(process.cwd(), `node_modules/@fontsource/onest/files/onest-${subset}-${weight}-normal.woff`),
        ),
      })),
    ),
  );
let fonts: ReturnType<typeof loadFonts> | undefined;

const svgUrl = (svg: string | Buffer) => `data:image/svg+xml;base64,${Buffer.from(svg).toString("base64")}`;

function qrUrl(text: string) {
  const { size, data } = create(text).modules;
  const path = Array.from(data, (dark, i) => (dark ? `M${i % size} ${Math.floor(i / size)}h1v1h-1z` : "")).join("");
  return svgUrl(
    `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${size} ${size}" width="200" height="200"><path fill="${ink}" d="${path}"/></svg>`,
  );
}

export async function GET(request: NextRequest, { params }: RouteContext<"/[locale]/trip/[destinationId]/card">) {
  const search = Object.fromEntries(request.nextUrl.searchParams);
  const [{ destination, query, place }, locale] = await Promise.all([
    loadTrip(params, Promise.resolve(search)),
    getLocale(),
  ]);
  const [card, landscape] = await Promise.all([
    getCardContent(destination, place),
    readFile(join(process.cwd(), "public", landscapePath(destination.id))),
  ]);
  const story = search.size !== "link";
  const { width, height } = cardSizes[story ? "story" : "link"];
  const pictureHeight = story ? 860 : 250;
  const pictureWidth = Math.max(width, pictureHeight * 2);

  return new ImageResponse(
    <div
      style={{
        display: "flex",
        flexDirection: "column",
        width,
        height,
        background: "#fff",
        color: ink,
        fontFamily: "Onest latin, Onest latin-ext, Onest cyrillic",
      }}
    >
      <div style={{ display: "flex", position: "relative", height: pictureHeight, overflow: "hidden" }}>
        {/* eslint-disable-next-line @next/next/no-img-element, jsx-a11y/alt-text -- drawn into a PNG */}
        <img
          src={svgUrl(landscape)}
          width={pictureWidth}
          height={pictureWidth / 2}
          style={{ position: "absolute", bottom: 0, left: (width - pictureWidth) / 2 }}
        />
        <div
          style={{
            position: "absolute",
            left: story ? 72 : 56,
            top: story ? 150 : 40,
            padding: story ? "14px 30px" : "8px 20px",
            borderRadius: story ? 30 : 18,
            background: "#fff",
            fontSize: story ? 56 : 34,
            fontWeight: 700,
          }}
        >
          {brand.name}
        </div>
      </div>
      <div
        style={{
          display: "flex",
          flexDirection: "column",
          flexGrow: 1,
          gap: story ? 20 : 8,
          padding: story ? "60px 72px 190px" : "28px 56px",
        }}
      >
        <div
          style={{
            fontSize: story ? (card.title.length > 18 ? 84 : 104) : 60,
            fontWeight: 700,
            lineHeight: 1.1,
            letterSpacing: "-0.03em",
          }}
        >
          {card.title}
        </div>
        <div style={{ fontSize: story ? 48 : 32, color: muted }}>{card.dates}</div>
        <div style={{ fontSize: story ? 68 : 44, fontWeight: 700, letterSpacing: "-0.02em" }}>{card.price}</div>
        {card.note && <div style={{ fontSize: story ? 36 : 26, color: muted }}>{card.note}</div>}
        {story && (
          <div style={{ display: "flex", flexDirection: "column", gap: 10, marginTop: 12, fontSize: 44 }}>
            {card.points.map((point) => (
              <div key={point}>{point}</div>
            ))}
          </div>
        )}
        {story && (
          <div
            style={{
              display: "flex",
              alignItems: "center",
              justifyContent: "space-between",
              marginTop: "auto",
              fontSize: 48,
              fontWeight: 700,
            }}
          >
            {siteUrl().host}
            {/* eslint-disable-next-line @next/next/no-img-element, jsx-a11y/alt-text -- drawn into a PNG */}
            <img
              src={qrUrl(new URL(tripPath(locale, destination.id, query), siteUrl()).href)}
              width={200}
              height={200}
            />
          </div>
        )}
      </div>
    </div>,
    {
      width,
      height,
      fonts: await (fonts ??= loadFonts()),
      headers: { "Cache-Control": "public, max-age=600" },
    },
  );
}
