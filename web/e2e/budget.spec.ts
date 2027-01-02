import { expect, test } from "@playwright/test";
import { addDays, todayInBaku } from "../src/lib/dates";
import { expectAccessible } from "./accessibility";

const depart = addDays(todayInBaku(), 70);
const dates = `from=BAK&depart=${depart}&return=${addDays(depart, 4)}`;

test("leads from a short budget to a cheaper trip", async ({ page, context, baseURL }) => {
  await context.addCookies([{ name: "citizenship", value: "AZ", url: baseURL }]);
  await page.addInitScript(() =>
    sessionStorage.setItem("amywhere.budget", JSON.stringify({ amount: "700", mode: "wholeTrip" })),
  );
  await page.goto(`/az/trip/venice?${dates}`);
  await expect(page.getByText("Büdcəniz çatmır")).toBeVisible();
  await page.getByRole("link", { name: "Təkliflərə bax" }).click();

  await expect(page.getByRole("heading", { name: "Venesiya üçün büdcə" })).toBeVisible();
  for (const name of ["Başqa tarix", "1 gecə az", "Ucuz gecələmə", "İstanbul, Türkiyə"]) {
    await expect(page.getByRole("heading", { name, exact: true })).toBeVisible();
  }
  const istanbul = page.getByRole("listitem").filter({ hasText: "İstanbul, Türkiyə" });
  await expect(istanbul.getByText(/Viza xidmət haqqı daxil deyil/)).toBeVisible();
  const fewerNights = page.getByRole("listitem").filter({ hasText: "1 gecə az" });
  await expect(fewerNights.getByText(/Şəhər vergisi daxil deyil/)).toBeVisible();
  for (const colorScheme of ["light", "dark"] as const) {
    await page.emulateMedia({ colorScheme });
    await expectAccessible(page);
  }
  await page.getByRole("link", { name: "Bununla hesabla: 1 gecə az" }).click();
  await expect(page).toHaveURL(new RegExp(`return=${addDays(depart, 3)}`));
  expect(page.url()).not.toContain("700");

  await page.getByRole("link", { name: "Geri" }).click();
  await expect(page).toHaveURL(/\/az\/trip\/venice\?/);
});

test("asks for a budget when there is none", async ({ page }) => {
  await page.goto(`/az/trip/venice/budget?${dates}`);
  await expect(page.getByRole("link", { name: "Büdcə yaz" })).toBeVisible();
});
