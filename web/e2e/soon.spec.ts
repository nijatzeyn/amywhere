import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";

const titles = { az: "Tezliklə", ru: "Скоро", en: "Coming soon", tr: "Yakında" };

for (const colorScheme of ["light", "dark"] as const) {
  for (const width of [320, 412, 1280]) {
    test(`placeholder is accessible in every language, ${colorScheme} ${width}px`, async ({ page }) => {
      await page.setViewportSize({ width, height: 800 });
      await page.emulateMedia({ colorScheme });
      for (const [locale, title] of Object.entries(titles)) {
        await page.goto(`/${locale}`);
        await expect(page.getByText(title, { exact: true })).toBeVisible();
        const { violations } = await new AxeBuilder({ page }).analyze();
        expect(violations.map((item) => item.id)).toEqual([]);
        expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBeLessThanOrEqual(0);
      }
    });
  }
}

test("every other path leads to the placeholder", async ({ page }) => {
  await page.goto("/");
  await expect(page).toHaveURL(/\/az$/);
  for (const path of ["/az/trip/venice", "/az/settings?from=BAK"]) {
    await page.goto(path);
    await expect(page).toHaveURL(/\/az$/);
  }
});

test("switches and remembers the language", async ({ page }) => {
  await page.goto("/az");
  await page.getByRole("link", { name: "Русский" }).click();
  await expect(page.getByText("Скоро", { exact: true })).toBeVisible();
  await expect(page.locator("html")).toHaveAttribute("lang", "ru");
  await page.goto("/");
  await expect(page).toHaveURL(/\/ru$/);
});

test("share and canonical links use the configured address", async ({ page }) => {
  await page.goto("/en");
  await expect(page.locator('link[rel="canonical"]')).toHaveAttribute("href", "https://site.example/en");
  await expect(page.locator('meta[property="og:url"]')).toHaveAttribute("content", "https://site.example/en");
  await expect(page.locator('link[rel="alternate"][hreflang="tr"]')).toHaveAttribute("href", "https://site.example/tr");
  const image = page.locator('meta[property="og:image"]');
  await expect(image).toHaveAttribute("content", "https://site.example/share.png");
  expect((await page.request.get("/share.png")).ok()).toBe(true);
  expect((await page.request.get("/icon.svg")).ok()).toBe(true);
});
