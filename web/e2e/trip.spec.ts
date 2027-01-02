import { expect, test, type BrowserContext } from "@playwright/test";
import { addDays, todayInBaku } from "../src/lib/dates";
import { expectAccessible } from "./accessibility";

const depart = addDays(todayInBaku(), 40);
const dates = `from=BAK&depart=${depart}&return=${addDays(depart, 4)}`;

const setCitizenship = (context: BrowserContext, baseURL: string | undefined) =>
  context.addCookies([{ name: "citizenship", value: "AZ", url: baseURL }]);

test("shows fare, visa timing, costs and places", async ({ page, context, baseURL }) => {
  await setCitizenship(context, baseURL);
  await page.goto(`/az/trip/venice?${dates}`);
  await expect(page.getByText("təxminən 307 AZN", { exact: true })).toBeVisible();
  await expect(page.getByRole("link", { name: "Bileti al" })).toHaveAttribute("href", /^https:/);
  await expect(page.getByText("Vizaya vaxt azdır")).toBeVisible();
  await expect(page.getByText("təxminən 180 AZN (90 EUR)")).toBeVisible();
  await expect(page.getByText("təsdiqlənməyib", { exact: true })).toBeVisible();
  await expect(page.getByText("Şəhər vergisi daxil deyil.")).toBeVisible();
  for (const price of ["40–60 AZN (20–30 EUR)", "pulsuz", "700 EGP", "qiymət məlumatı yoxdur"]) {
    await expect(page.getByText(price, { exact: true })).toBeVisible();
  }
  for (const colorScheme of ["light", "dark"] as const) {
    await page.emulateMedia({ colorScheme });
    await expectAccessible(page);
  }
});

test("offers near dates when there is no fare", async ({ page, context, baseURL }) => {
  await setCitizenship(context, baseURL);
  await page.goto(`/az/trip/rome?${dates}`);
  await expect(page.getByRole("heading", { name: "Yaxın tarixlərin qiyməti" })).toBeVisible();
  await expect(page.getByText("Cəm (biletsiz)")).toBeVisible();
  await page.getByRole("link", { name: /^Bax:/ }).first().click();
  await expect(page).toHaveURL(new RegExp(`depart=${addDays(depart, 3)}`));
});

test("keeps the page useful when the fare source is down", async ({ page }) => {
  await page.goto(`/az/trip/paris?${dates}`);
  await expect(page.getByText("Qiyməti indi ala bilmədik")).toBeVisible();
  await expect(page.getByRole("link", { name: "Qiymətə saytda bax" })).toBeVisible();
  await expect(page.getByText("Viza məlumatı üçün vətəndaşlığı seçin")).toBeVisible();
  await expect(page.getByRole("heading", { name: "Səfərin tam xərci" })).toBeVisible();
});

test("sends links with too distant dates back to the search", async ({ page }) => {
  const day = addDays(todayInBaku(), 360);
  await page.goto(`/az/trip/venice?from=BAK&depart=${day}&return=${addDays(day, 3)}`);
  await expect(page).toHaveURL(/\/az\?.*to=venice/);
});

test("warnings stay above the ticket button, even when they load late", async ({ page, context, baseURL }) => {
  await setCitizenship(context, baseURL);
  const above = async (text: string, button: string) => {
    const [warning, link] = [page.getByText(text), page.getByRole("link", { name: button })];
    await expect(warning).toBeVisible();
    await expect(link).toBeVisible();
    expect((await warning.boundingBox())!.y).toBeLessThan((await link.boundingBox())!.y);
  };
  await page.goto(`/az/trip/berlin?${dates}`, { waitUntil: "commit" });
  await above("Viza şərtləri yoxlanılır…", "Bileti al");
  await above("Vizaya vaxt azdır", "Bileti al");
  await page.goto(`/az/trip/paris?${dates}`);
  await above("Vizaya vaxt azdır", "Qiymətə saytda bax");
  await page.goto(`/az/trip/venice?${dates}`);
  await above("Bu tarixlərdə: daşqın. Ətraflı", "Bileti al");
});

test("shows events, risks and local fees, or says there is no data", async ({ page }) => {
  await page.goto(`/az/trip/venice?${dates}`);
  for (const text of ["Nümunə festival", "Səfəri 3 gün əvvələ çəksəniz, düşər.", "Nümunə məsləhət.", "Nümunə vergi"]) {
    await expect(page.getByText(text)).toBeVisible();
  }
  await page.goto(`/az/trip/rome?${dates}`);
  await expect(page.getByText("Bu şəhər üçün məlumat hələ yoxdur.")).toHaveCount(3);
});

test("an old link leads to choosing new dates", async ({ page }) => {
  const day = addDays(todayInBaku(), -2);
  await page.goto(`/az/trip/venice?from=TBS&depart=${day}&return=${addDays(day, 3)}`);
  await expect(page.getByText("Bu səfərin tarixi keçib")).toBeVisible();
  await expectAccessible(page);
  await page.getByRole("link", { name: "Yeni tarix seçin" }).click();
  await expect(page).toHaveURL(/\/az\/dates\?from=TBS&to=venice$/);
});

test("shares a card and a link without personal data", async ({ page, context, baseURL }) => {
  await setCitizenship(context, baseURL);
  await page.goto(`/az/trip/venice?${dates}`);
  await page.getByRole("link", { name: "Səfəri paylaş" }).click();
  const card = page.getByRole("img", { name: /Venesiya, İtaliya.*Bilet təxminən 307 AZN/ });
  await expect.poll(() => card.evaluate((image: HTMLImageElement) => image.naturalWidth)).toBe(1080);
  await expectAccessible(page);
  await page.evaluate(() => {
    const clipboard = { writeText: async (text: string) => void (document.title = text) };
    Object.defineProperty(navigator, "clipboard", { value: clipboard });
  });
  await page.getByRole("button", { name: "Linki köçür" }).click();
  await expect(page.getByText("Link köçürüldü")).toBeVisible();
  expect(await page.title()).toMatch(/\/az\/trip\/venice\?from=BAK&depart=[\d-]+&return=[\d-]+$/);
});

test("link preview is an image of the trip", async ({ page, request }) => {
  await page.goto(`/az/trip/rome?${dates}`);
  const url = await page.locator('meta[property="og:image"]').getAttribute("content");
  const response = await request.get(new URL(url!).pathname + new URL(url!).search);
  expect(response.headers()["content-type"]).toBe("image/png");
});

test("calendar stops at the last departure day", async ({ page }) => {
  await page.goto("/az/dates?from=BAK");
  const next = page.getByRole("button", { name: "Növbəti ay" });
  for (let month = 0; month < 11; month++) await next.click();
  await expect(next).toHaveCount(0);
});
