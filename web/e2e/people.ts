import { randomInt, randomUUID } from 'node:crypto'
import { test as base, devices, expect, type Page } from '@playwright/test'
import { text } from './texts'

export interface Person {
  page: Page
  username: string
  password: string
  firstName: string
  lastName: string
  phone: string
}

interface Look {
  firstName?: string
  lastName?: string
  screen?: 'laptop' | 'phone'
}

type Meet = (look?: Look) => Promise<Person>

const { viewport, userAgent, deviceScaleFactor, isMobile, hasTouch } = devices['Pixel 7']
const screens = {
  laptop: { viewport: { width: 1280, height: 800 } },
  phone: { viewport, userAgent, deviceScaleFactor, isMobile, hasTouch },
}

export const test = base.extend<{ meet: Meet }>({
  meet: async ({ browser }, use) => {
    const pages: Page[] = []
    await use(async ({ firstName = 'Айгерим', lastName = 'Сатпаева', screen = 'laptop' } = {}) => {
      const context = await browser.newContext(screens[screen])
      const page = await context.newPage()
      pages.push(page)
      const person = {
        page,
        firstName,
        lastName,
        username: `e2e-${randomUUID().slice(0, 13)}`,
        password: randomUUID(),
        phone: `799${randomInt(1_000_000, 10_000_000)}`,
      }
      await register(person)
      return person
    })
    await Promise.all(pages.map((page) => page.context().close()))
  },
})

async function register({ page, username, password, firstName, lastName }: Person): Promise<void> {
  await page.goto('/')
  await page.getByRole('button', { name: text.welcome.register }).click()
  await page.getByRole('textbox', { name: 'Имя пользователя' }).fill(username)
  await page.getByRole('textbox', { name: 'Пароль', exact: true }).fill(password)
  await page.getByRole('textbox', { name: 'Подтверждение пароля' }).fill(password)
  await page.getByRole('textbox', { name: 'E-mail' }).fill(`${username}@example.com`)
  await page.getByRole('textbox', { name: 'Имя', exact: true }).fill(firstName)
  await page.getByRole('textbox', { name: 'Фамилия' }).fill(lastName)
  await page.getByRole('button', { name: text.welcome.register }).click()
  await expect(page.getByRole('heading', { name: text.onboarding.title })).toBeVisible()
}

export async function signIn({ page, username, password }: Person): Promise<void> {
  await page.getByRole('button', { name: text.welcome.signIn }).click()
  await page.getByRole('textbox', { name: 'Имя пользователя' }).fill(username)
  await page.getByRole('textbox', { name: 'Пароль', exact: true }).fill(password)
  await page.getByRole('button', { name: text.welcome.signIn }).click()
}

export async function becomeClient({ page, phone, firstName, lastName }: Person): Promise<void> {
  await page.goto('/onboarding')
  await page.getByLabel(text.phone.label).fill(phone)
  await page.getByLabel(text.onboarding.firstName, { exact: true }).fill(firstName)
  await page.getByLabel(text.onboarding.lastName).fill(lastName)
  await page.getByRole('button', { name: text.onboarding.submit }).click()
  await expect(page.getByRole('heading', { name: firstName })).toBeVisible()
}

export async function openAccount({ page }: Person): Promise<void> {
  await page.goto('/')
  await page.getByRole('button', { name: text.accounts.open }).click()
  await page.getByRole('dialog').getByRole('button', { name: text.accounts.open }).click()
  await expect(accountCard(page)).toBeVisible()
}

export async function topUp({ page }: Person, amount: string): Promise<void> {
  await page.goto('/')
  await page.getByRole('link', { name: text.topUp.start }).click()
  await page.getByLabel(text.amount.label).fill(amount)
  await page.getByRole('button', { name: text.topUp.start, exact: true }).click()
  await expect(page.getByRole('heading', { name: text.accounts.names.KZT })).toBeVisible()
}

export async function becomeRichClient(person: Person, amount: string): Promise<void> {
  await becomeClient(person)
  await openAccount(person)
  await topUp(person, amount)
}

export function accountCard(page: Page) {
  return page.getByRole('link', { name: text.accounts.names.KZT })
}

export async function expectBalance(page: Page, amount: string): Promise<void> {
  await expect(accountCard(page).getByText(amount, { exact: true })).toBeVisible()
}

export { expect }
