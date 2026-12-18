import {
  expectBalance,
  becomeClient,
  becomeRichClient,
  expect,
  openAccount,
  test,
  type Person,
} from './people'
import { text } from './texts'

async function prepareTransfer({ page }: Person, phone: string, amount: string): Promise<void> {
  await page.goto('/transfer')
  await page.getByLabel(text.transfer.recipientPhone).fill(phone)
  await page.getByRole('button', { name: text.app.next }).click()
  await page.getByLabel(text.amount.label).fill(amount)
  await page.getByRole('button', { name: text.app.next }).click()
  await expect(page.getByRole('heading', { name: text.transfer.confirmTitle })).toBeVisible()
}

test('a new client sends money by phone number and the recipient sees it', async ({ meet }) => {
  const alice = await meet({ firstName: 'Алия', lastName: 'Омарова', screen: 'phone' })
  const bob = await meet({ firstName: 'Болат', lastName: 'Серик' })
  await becomeRichClient(alice, '10000')
  await becomeClient(bob)
  await openAccount(bob)

  await prepareTransfer(alice, bob.phone, '2500,50')
  await expect(alice.page.getByRole('definition').filter({ hasText: 'Болат С.' })).toBeVisible()
  await alice.page.getByRole('button', { name: text.transfer.send }).click()
  await expect(alice.page.getByRole('heading', { name: text.transfer.results.COMPLETED.title })).toBeVisible()

  await alice.page.getByRole('link', { name: text.notFound.home }).click()
  await expectBalance(alice.page, '7 499,50 ₸')
  await expect(alice.page.getByRole('listitem').filter({ hasText: 'Болат С.' })).toContainText('2 500,50 ₸')

  await bob.page.goto('/')
  await expectBalance(bob.page, '2 500,50 ₸')
  await expect(async () => {
    await bob.page.goto('/notifications')
    await expect(bob.page.getByText('Алия О.')).toBeVisible({ timeout: 2_000 })
  }).toPass()
})

test('a transfer whose answer was lost is charged once', async ({ meet }) => {
  const alice = await meet({ firstName: 'Алия' })
  const bob = await meet({ firstName: 'Болат' })
  await becomeRichClient(alice, '10000')
  await becomeClient(bob)
  await openAccount(bob)
  await prepareTransfer(alice, bob.phone, '1000')
  const keys: (string | undefined)[] = []
  await alice.page.route('**/api/bank/v1/transfers', async (route) => {
    keys.push(route.request().headers()['idempotency-key'])
    await route.fetch()
    await route.abort('connectionreset')
  })

  await alice.page.getByRole('button', { name: text.transfer.send }).click()
  await expect(alice.page.getByRole('alert')).toContainText(text.errors.unknownOutcome)
  await alice.page.unroute('**/api/bank/v1/transfers')
  const repeated = alice.page.waitForRequest('**/api/bank/v1/transfers')
  await alice.page.getByRole('button', { name: text.app.retry }).click()
  await expect(alice.page.getByRole('heading', { name: text.transfer.results.COMPLETED.title })).toBeVisible()

  keys.push((await repeated).headers()['idempotency-key'])
  expect(keys[0]).toBeTruthy()
  expect(new Set(keys).size).toBe(1)
  await alice.page.goto('/')
  await expectBalance(alice.page, '9 000 ₸')
  await bob.page.goto('/')
  await expectBalance(bob.page, '1 000 ₸')
})

test('nobody sees the account of another client', async ({ meet }) => {
  const alice = await meet()
  const bob = await meet()
  await becomeRichClient(alice, '5000')
  await becomeClient(bob)
  const account = new URL(alice.page.url()).pathname

  await bob.page.goto(account)

  await expect(bob.page.getByText(text.errors.codes.ACCOUNT_NOT_FOUND)).toBeVisible()
  await expect(bob.page.getByText('5 000')).toBeHidden()
})
