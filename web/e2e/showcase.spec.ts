import type { Page } from '@playwright/test'
import { en } from '../src/shared/i18n/en'
import { becomeClient, becomeRichClient, expect, openAccount, test, type Person } from './people'
import { addProduct, openShop } from './shop'
import { text } from './texts'

const FOLDER = '../demo/screens'
const GOODS = [
  { title: 'Cast iron kettle, 2 L', price: '18900', stock: 12 },
  { title: 'Oak reading lamp', price: '24500', stock: 4 },
  { title: 'Felt slippers', price: '9800', stock: 30 },
  { title: 'Mountain honey, 500 g', price: '4200', stock: 55 },
  { title: 'Ceramic bowl for baursaks', price: '7600', stock: 9 },
  { title: 'Wool blanket, 150 × 200', price: '32000', stock: 6 },
]

async function send({ page }: Person, recipient: Person, amount: string): Promise<void> {
  await page.goto('/transfer')
  await page.getByLabel(text.transfer.recipientPhone).fill(recipient.phone)
  await page.getByRole('button', { name: text.app.next }).click()
  await page.getByLabel(text.amount.label).fill(amount)
  await page.getByRole('button', { name: text.app.next }).click()
  await page.getByRole('button', { name: text.transfer.send }).click()
  await expect(page.getByRole('heading', { name: text.transfer.results.COMPLETED.title })).toBeVisible()
}

async function switchToEnglish(page: Page): Promise<void> {
  await page.goto('/settings')
  await page.getByText('English', { exact: true }).click()
  await expect(page.getByRole('heading', { name: en.pages.settings })).toBeVisible()
}

async function shoot(page: Page, name: string, height = page.viewportSize()?.height ?? 0): Promise<void> {
  await page.waitForLoadState('networkidle')
  const clip = { x: 0, y: 0, width: page.viewportSize()?.width ?? 0, height }
  await page.screenshot({ path: `${FOLDER}/${name}.png`, animations: 'disabled', clip })
}

async function ask(page: Page, question: string): Promise<void> {
  const thinking = page.getByRole('paragraph').filter({ hasText: en.assistant.thinking })
  const retry = page.getByRole('button', { name: en.app.retry })
  await page.getByLabel(en.assistant.question).fill(question)
  await page.getByRole('button', { name: en.assistant.send }).click()
  await expect(thinking).toBeVisible()
  await expect(async () => {
    if (await retry.isVisible()) {
      await retry.click()
    }
    await expect(thinking).toBeHidden({ timeout: 30_000 })
    await expect(retry).toBeHidden({ timeout: 1_000 })
  }).toPass({ timeout: 100_000, intervals: [5_000] })
}

test('takes the screenshots of the README', async ({ meet }) => {
  test.setTimeout(240_000)
  const alice = await meet({ firstName: 'Alice', lastName: 'Smith', screen: 'phone' })
  const bob = await meet({ firstName: 'Bob', lastName: 'Brown' })
  const carol = await meet({ firstName: 'Carol', lastName: 'Clark' })
  await becomeRichClient(alice, '350000')
  await becomeRichClient(bob, '90000')
  await becomeClient(carol)
  await openAccount(carol)
  await send(alice, bob, '45000')
  await send(bob, alice, '12500')
  await send(alice, carol, '28000')
  await openShop(carol, 'Shanyrak Home')
  for (const goods of GOODS.toReversed()) {
    await addProduct(carol, goods)
  }

  await switchToEnglish(alice.page)
  await alice.page.goto('/')
  await expect(alice.page.getByText('Carol C.')).toBeVisible()
  await expect(alice.page.getByRole('link', { name: en.accounts.names.KZT })).toBeVisible()
  await shoot(alice.page, 'home')

  await alice.page.goto('/transfer')
  await alice.page.getByLabel(en.transfer.recipientPhone).fill(bob.phone)
  await alice.page.getByRole('button', { name: en.app.next }).click()
  await alice.page.getByLabel(en.amount.label).fill('15000')
  await alice.page.getByRole('button', { name: en.app.next }).click()
  await expect(alice.page.getByRole('heading', { name: en.transfer.confirmTitle })).toBeVisible()
  await shoot(alice.page, 'transfer')

  await alice.page.goto('/assistant')
  await ask(alice.page, 'How much did I send to Bob this month?')
  await ask(alice.page, 'And how much money do I have left?')
  await shoot(alice.page, 'assistant')

  await switchToEnglish(bob.page)
  await bob.page.emulateMedia({ colorScheme: 'dark' })
  await bob.page.goto('/market')
  await expect(bob.page.getByText('Oak reading lamp').first()).toBeVisible()
  await shoot(bob.page, 'market', 546)
})
