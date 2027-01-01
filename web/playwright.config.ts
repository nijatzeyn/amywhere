import { defineConfig, devices } from "@playwright/test";

const port = 3100;
const soonPort = 3101;

// Runs against a production build: `npm run build` first.
export default defineConfig({
  testDir: "./e2e",
  fullyParallel: true,
  use: { baseURL: `http://localhost:${port}`, locale: "az" },
  projects: [
    { name: "mobile", testIgnore: /soon/, use: { ...devices["Pixel 7"] } },
    { name: "desktop", testIgnore: /soon/, use: { viewport: { width: 1280, height: 900 } } },
    { name: "soon", testMatch: /soon/, use: { ...devices["Pixel 7"], baseURL: `http://localhost:${soonPort}` } },
  ],
  webServer: [
    {
      command: `npx next start -p ${port}`,
      url: `http://localhost:${port}/az`,
      env: { API_MOCK: "1", COMING_SOON: "" },
    },
    {
      // No API settings on purpose: the placeholder must not need the backend.
      command: `npx next start -p ${soonPort}`,
      url: `http://localhost:${soonPort}/az`,
      env: { COMING_SOON: "1", SITE_URL: "https://site.example" },
    },
  ],
});
