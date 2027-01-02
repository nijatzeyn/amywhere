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

test("sends links with past or too distant dates back to the search", async ({ page }) => {
  const today = todayInBaku();
  for (const day of [addDays(today, -2), addDays(today, 360)]) {
    await page.goto(`/az/trip/venice?from=BAK&depart=${day}&return=${addDays(day, 3)}`);
    await expect(page).toHaveURL(/\/az\?.*to=venice/);
  }
});

test("calendar stops at the last departure day", async ({ page }) => {
  await page.goto("/az/dates?from=BAK");
  const next = page.getByRole("button", { name: "Növbəti ay" });
  for (let month = 0; month < 11; month++) await next.click();
  await expect(next).toHaveCount(0);
});
