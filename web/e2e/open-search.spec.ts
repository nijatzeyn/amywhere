import { expect, test, type Page } from "@playwright/test";
import { addDays, todayInBaku } from "../src/lib/dates";
import { expectAccessible } from "./accessibility";

const depart = addDays(todayInBaku(), 70);
const dates = `from=BAK&depart=${depart}&return=${addDays(depart, 3)}`;

async function expectAccessibleInBothThemes(page: Page) {
  for (const colorScheme of ["light", "dark"] as const) {
    await page.emulateMedia({ colorScheme });
    await expectAccessible(page);
  }
}

test("finds trips for a budget", async ({ page, context, baseURL }) => {
  await page.goto(`/az?${dates}`);
  await page.getByRole("link", { name: "Hara gedim?" }).click();
  await expect(page.getByRole("heading", { level: 1 })).toHaveText("Büdcəni yazın, istiqaməti biz tapaq");
  await page.getByRole("button", { name: "Mənə səfər tap" }).click();
  await expect(page.getByText("2 sahəni düzəldin")).toBeVisible();
  await expectAccessibleInBothThemes(page);

  await context.addCookies([{ name: "citizenship", value: "AZ", url: baseURL }]);
  await page.reload();
  await page.getByLabel("Büdcə, AZN").fill("600");
  await page.getByRole("button", { name: "Mənə səfər tap" }).click();
  await expect(page.getByRole("heading", { name: "600 AZN-ə 2 səfər" })).toBeVisible();
  await expect(page.getByText("Nümunə festival, səfərinizə düşür.")).toBeVisible();
  expect(page.url()).not.toContain("600");
  await expectAccessibleInBothThemes(page);
  await page.getByRole("link", { name: "Səfərə bax: Tbilisi, Gürcüstan" }).click();
  await expect(page).toHaveURL(/\/az\/trip\/tbilisi\?/);
});

for (const [amount, text] of [
  ["200", "200 AZN-ə səfər tapmadıq"],
  ["50", "Bəzi şəhərlərin qiymətini ala bilmədik. Bir azdan yenidən yoxlayın."],
] as const) {
  test(`explains an empty result for ${amount} AZN`, async ({ page, context, baseURL }) => {
    await context.addCookies([{ name: "citizenship", value: "AZ", url: baseURL }]);
    await page.addInitScript(
      (value) => sessionStorage.setItem("amywhere.budget", JSON.stringify({ amount: value, mode: "wholeTrip" })),
      amount,
    );
    await page.goto(`/az/surprise?${dates}`);
    await expect(page.getByText(text)).toBeVisible();
    await expect(page.getByText("50 AZN-ə səfər tapmadıq")).toHaveCount(0);
  });
}

test("lists every city by price and filters them", async ({ page, context, baseURL }) => {
  await context.addCookies([{ name: "citizenship", value: "AZ", url: baseURL }]);
  await page.goto(`/az/to?${dates}`);
  await page.getByRole("link", { name: /^İstənilən yer/ }).click();
  await page.getByRole("button", { name: "Səfəri göstər" }).click();
  await expect(page.getByText(/^14 şəhərdən \d+ şəhərdə qiymət var$/)).toBeVisible();
  await expect(page.getByRole("heading", { name: "Bu tarixlərə qiymət tapılmadı" })).toBeVisible();
  await expectAccessibleInBothThemes(page);

  const venice = page.getByRole("heading", { name: "Venesiya, İtaliya" });
  await expect(venice).toBeVisible();
  await page.getByRole("button", { name: "Birbaşa uçuş" }).click();
  await expect(venice).toHaveCount(0);
  await page.getByRole("button", { name: "Populyar yerlər" }).click();
  await expect(page.getByText("2 şəhərdən 2 şəhərdə qiymət var")).toBeVisible();
});
