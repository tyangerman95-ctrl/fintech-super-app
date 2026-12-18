import { defineConfig } from '@playwright/test'

export default defineConfig({
  testDir: 'e2e',
  outputDir: 'e2e-results/artifacts',
  timeout: 90_000,
  expect: { timeout: 15_000 },
  fullyParallel: true,
  workers: 2,
  reporter: [['list'], ['html', { open: 'never', outputFolder: 'e2e-results/report' }]],
  use: {
    baseURL: process.env.WEB_URL ?? 'http://localhost:8080',
    channel: 'chrome',
    locale: 'ru-RU',
    timezoneId: 'Asia/Almaty',
    trace: 'retain-on-failure',
  },
  projects: [
    { name: 'scenarios', testIgnore: 'showcase.spec.ts' },
    { name: 'showcase', testMatch: 'showcase.spec.ts', fullyParallel: false },
  ],
})
