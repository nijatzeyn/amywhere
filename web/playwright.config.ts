import { defineConfig, devices } from "@playwright/test";

const port = 3100;

// Runs against a production build: `npm run build` first.
export default defineConfig({
  testDir: "./e2e",
  fullyParallel: true,
  use: { baseURL: `http://localhost:${port}`, locale: "az" },
  projects: [
    { name: "mobile", use: { ...devices["Pixel 7"] } },
    { name: "desktop", use: { viewport: { width: 1280, height: 900 } } },
  ],
  webServer: {
    command: `npx next start -p ${port}`,
    url: `http://localhost:${port}/az`,
    env: { API_MOCK: "1" },
  },
});
