import { accountCard, becomeClient, becomeRichClient, expect, signIn, test } from './people'
import { text } from './texts'

test('signing in returns to the page that was asked for', async ({ meet }) => {
  const alice = await meet()
  const { page } = alice
  await becomeClient(alice)

  await page.goto('/settings')
  await page.getByRole('button', { name: text.settings.signOut }).click()
  await expect(page.getByRole('heading', { name: text.welcome.title })).toBeVisible()
  await page.goto('/notifications')
  await expect(page.getByRole('heading', { name: text.welcome.title })).toBeVisible()
  await signIn(alice)

  await expect(page).toHaveURL(/\/notifications$/)
  await expect(page.getByRole('heading', { name: text.pages.notifications })).toBeVisible()
})

test('the language and hidden amounts survive a reload', async ({ meet }) => {
  const alice = await meet()
  const { page } = alice
  await becomeRichClient(alice, '5000')

  await page.goto('/')
  await page.getByRole('button', { name: text.money.hide }).click()
  await page.reload()
  await expect(accountCard(page)).toContainText('••••')
  await expect(accountCard(page)).not.toContainText('5 000')

  await page.goto('/settings')
  await page.getByText('English', { exact: true }).click()
  await expect(page.getByRole('heading', { name: 'Settings' })).toBeVisible()
  await page.reload()

  await expect(page.getByRole('heading', { name: 'Settings' })).toBeVisible()
  await expect(page.locator('html')).toHaveAttribute('lang', 'en')
})
