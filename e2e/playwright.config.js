import { defineConfig } from '@playwright/test';

if (!process.env.BASE_URL) {
  throw new Error('Set BASE_URL to the address of the site to test');
}

export default defineConfig({
  timeout: 180_000,               // for the whole test: the free servers are slow
  expect: { timeout: 30_000 },    // how long to wait for something to appear on the page
  retries: process.env.CI ? 1 : 0,
  use: {
    baseURL: process.env.BASE_URL,
    screenshot: 'only-on-failure',
    trace: 'retain-on-failure',   // a step-by-step recording
  },
});
