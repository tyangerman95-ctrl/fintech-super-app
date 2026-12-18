import { randomUUID } from 'node:crypto'
import AxeBuilder from '@axe-core/playwright'
import type { Page } from '@playwright/test'
import { accountCard, becomeRichClient, expect, test } from './people'
import { addProduct, openShop } from './shop'
import { text } from './texts'

const RULES = ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa']
const THEMES = ['light', 'dark'] as const
const NARROWEST = { width: 320, height: 640 }

async function problemsOn(page: Page): Promise<string[]> {
  const found: string[] = []
  for (const colorScheme of THEMES) {
    await page.emulateMedia({ colorScheme, reducedMotion: 'reduce' })
    const { violations } = await new AxeBuilder({ page }).withTags(RULES).analyze()
    found.push(
      ...violations.flatMap(({ id, nodes }) =>
        nodes.map(
          ({ target, failureSummary }) => `${colorScheme} ${id} ${target.join(' ')} ${failureSummary}`,
        ),
      ),
    )
  }
  const size = page.viewportSize()
  await page.setViewportSize(NARROWEST)
  found.push(...(await partsOutsideTheScreen(page)))
  if (size) {
    await page.setViewportSize(size)
  }
  return found
}

async function partsOutsideTheScreen(page: Page): Promise<string[]> {
  let parts: string[] = []
  await expect
    .poll(async () => (parts = await page.evaluate(findPartsOutsideTheScreen)), { timeout: 2_000 })
    .toEqual([])
    .catch(() => undefined)
  return parts
}

function findPartsOutsideTheScreen(): string[] {
  const { scrollWidth, clientWidth } = document.documentElement
  if (scrollWidth <= clientWidth) {
    return []
  }
  return [...document.body.querySelectorAll('*')]
    .filter((element) => element.getBoundingClientRect().right > clientWidth)
    .map(({ tagName, textContent }) => `narrow screen: ${tagName} ${textContent.trim().slice(0, 60)}`)
}

async function checkPages(page: Page, paths: string[]): Promise<void> {
  for (const path of paths) {
    await page.goto(path)
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
    await page.waitForLoadState('networkidle')
    expect.soft(await problemsOn(page), path).toEqual([])
  }
}

test('the pages before signing in follow WCAG 2.2 AA', async ({ page }) => {
  await page.goto('/')
  await expect(page.getByRole('heading', { name: text.welcome.title })).toBeVisible()
  expect.soft(await problemsOn(page), 'welcome').toEqual([])

  await page.getByRole('button', { name: text.welcome.signIn }).click()
  await expect(page.getByRole('textbox', { name: 'Имя пользователя' })).toBeVisible()
  expect.soft(await problemsOn(page), 'sign in').toEqual([])

  await page.getByRole('link', { name: text.welcome.register }).click()
  await expect(page.getByRole('textbox', { name: 'E-mail' })).toBeVisible()
  expect.soft(await problemsOn(page), 'registration').toEqual([])
})

test('the pages of the bank follow WCAG 2.2 AA', async ({ meet }) => {
  const client = await meet()
  const { page } = client
  expect.soft(await problemsOn(page), 'onboarding').toEqual([])
  await becomeRichClient(client, '5000')
  const account = new URL(page.url()).pathname

  await checkPages(page, [
    '/',
    account,
    `${account}/top-up`,
    `/accounts/${randomUUID()}`,
    '/transfer',
    '/assistant',
    '/notifications',
    '/settings',
    '/no-such-page',
  ])

  await page.goto('/')
  await expect(accountCard(page)).toBeVisible()
  await page.getByRole('button', { name: text.accounts.open }).click()
  await expect(page.getByRole('dialog')).toBeVisible()
  expect.soft(await problemsOn(page), 'a dialog').toEqual([])
})

test('the pages of the market follow WCAG 2.2 AA', async ({ meet }) => {
  const seller = await meet()
  const { page } = seller
  await becomeRichClient(seller, '5000')
  await openShop(seller, 'Дом и чай')
  const product = await addProduct(seller, { title: 'Чайник на два литра', price: '12000', stock: 5 })

  await checkPages(page, [
    '/market',
    product,
    '/market/orders',
    '/shop',
    '/shop/products/new',
    '/shop/orders',
  ])

  await page.goto('/shop/products/new')
  await page.getByRole('button', { name: text.shop.addProduct }).click()
  await expect(page.getByText(text.newProduct.titleMissing)).toBeVisible()
  expect.soft(await problemsOn(page), 'a form with mistakes').toEqual([])
})
