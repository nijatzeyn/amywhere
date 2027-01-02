import { expect, test } from "@playwright/test";
import { addDays, todayInBaku } from "../src/lib/dates";
import { expectAccessible } from "./accessibility";

const depart = addDays(todayInBaku(), 40);
const back = addDays(depart, 4);
const filled = `from=BAK&to=venice&depart=${depart}&return=${back}`;

test("finds a trip from an empty search, keeping the budget out of URLs", async ({ page }) => {
  const urls: string[] = [];
  page.on("request", (request) => urls.push(request.url()));

  await page.goto("/az");
  await page.getByLabel("Büdcə, AZN").fill("1234");

  await page.getByRole("link", { name: /^Hara:/ }).click();
  await page.getByLabel("Şəhər və ya ölkə").fill("ven");
  await expect(page.getByRole("heading", { name: "1 şəhər" })).toBeVisible();
  await page.getByRole("link", { name: /Venesiya/ }).click();

  await page.getByRole("link", { name: /^Gediş:/ }).click();
  await page.getByRole("button", { name: "Növbəti ay" }).click();
  await page.getByRole("button", { name: /^10 / }).click();
  await page.getByRole("button", { name: /^14 / }).click();
  await expect(page.getByText("5 gün, 4 gecə")).toBeVisible();
  await page.getByRole("button", { name: "Tarixləri seç" }).click();

  await page.getByRole("link", { name: /^Vətəndaşlıq/ }).click();
  await page.getByLabel("Azərbaycan", { exact: true }).check();
  await page.getByRole("button", { name: "Yadda saxla" }).click();

  await expect(page.getByRole("link", { name: /^Vətəndaşlıq.*: Azərbaycan, dəyiş/ })).toBeVisible();
  await expect(page.getByLabel("Büdcə, AZN")).toHaveValue("1234");
  await page.getByRole("button", { name: "Səfəri göstər" }).click();

  await expect(page.getByRole("heading", { name: "Venesiya, İtaliya" })).toBeVisible();
  await expect(page.getByText("1234 AZN, bütün səfər üçün")).toBeVisible();
  await expect(page.getByText("Qənaətlə çata bilər")).toBeVisible();
  expect(urls.filter((url) => url.includes("1234"))).toEqual([]);
});

test("shows every error and moves focus to the summary", async ({ page }) => {
  await page.goto("/az");
  await page.getByLabel("Büdcə, AZN").fill("0");
  await page.getByRole("button", { name: "Səfəri göstər" }).click();
  await expect(page.getByText("4 sahəni düzəldin")).toBeVisible();
  await expect(page.locator(":focus")).toContainText("4 sahəni düzəldin");
  await expect(page.getByLabel("Büdcə, AZN")).toHaveAttribute("aria-invalid", "true");
  await expectAccessible(page);
});

test("finds a city by its name in another language", async ({ page }) => {
  await page.goto("/az/to?from=BAK&q=Венеция");
  await expect(page.getByRole("link", { name: /Venesiya/ })).toBeVisible();
  await page.goto("/az/to?from=BAK&q=VENEDIK");
  await expect(page.getByRole("link", { name: /Venesiya/ })).toBeVisible();
});

test("searches without a citizenship", async ({ page }) => {
  await page.goto(`/az?${filled}`);
  await page.getByRole("button", { name: "Səfəri göstər" }).click();
  await expect(page.getByText("Viza məlumatı üçün vətəndaşlığı seçin")).toBeVisible();
  await expect(page.getByText(/Viza xərci daxil deyil/)).toBeVisible();
});

test("keeps the search and budget when the language changes", async ({ page }) => {
  await page.goto(`/az?${filled}`);
  await page.getByLabel("Büdcə, AZN").fill("900");
  await page.getByRole("link", { name: /dili və vətəndaşlığı/ }).click();
  await page.getByLabel("English").check();
  await page.getByRole("button", { name: "Yadda saxla" }).click();
  await expect(page.getByRole("link", { name: "To: Venice, Italy, change" })).toBeVisible();
  await expect(page.locator("html")).toHaveAttribute("lang", "en");
  await expect(page.getByLabel("Budget, AZN")).toHaveValue("900");
  expect(new URL(page.url()).searchParams.get("depart")).toBe(depart);

  await page.goto("/");
  await expect(page).toHaveURL(/\/en$/);
});

test("hides ideas for an origin without support", async ({ page }) => {
  await page.goto("/az?from=BAK");
  await expect(page.getByRole("heading", { name: "Səfər ideyaları" })).toBeVisible();
  await page.goto("/az?from=LON");
  await expect(page.getByRole("link", { name: /Haradan: London/ })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Səfər ideyaları" })).toHaveCount(0);
});

test("sends a trip link without dates back to the search", async ({ page }) => {
  await page.goto("/az/trip/venice");
  await expect(page).toHaveURL(/\/az\?.*to=venice/);
});

test("unknown pages are localized 404s", async ({ page }) => {
  const response = await page.goto("/ru/nope");
  expect(response?.status()).toBe(404);
  await expect(page.getByRole("heading", { name: "Такой страницы нет" })).toBeVisible();
});

for (const colorScheme of ["light", "dark"] as const) {
  test(`screens are accessible and never scroll sideways, ${colorScheme}`, async ({ page }) => {
    test.slow();
    await page.emulateMedia({ colorScheme });
    for (const locale of ["az", "ru", "en", "tr"]) {
      for (const path of ["", "/from", "/to", "/dates", "/settings", "/trip/venice", "/trip/rome", "/trip/paris"]) {
        await page.goto(`/${locale}${path}?${filled}`);
        await expectAccessible(page);
        const overflow = await page.evaluate(() => document.documentElement.scrollWidth - innerWidth);
        expect(overflow, `${locale}${path}`).toBeLessThanOrEqual(0);
      }
    }
  });
}
