import { expect, type Person } from './people'
import { text } from './texts'

export interface Goods {
  title: string
  price: string
  stock: number
  description?: string
}

export async function openShop({ page }: Person, name: string): Promise<void> {
  await page.goto('/shop')
  await page.getByRole('link', { name: text.shop.open }).click()
  await page.getByLabel(text.openShop.name).fill(name)
  await page.getByRole('button', { name: text.shop.open }).click()
  await expect(page.getByRole('heading', { name })).toBeVisible()
}

export async function addProduct({ page }: Person, goods: Goods): Promise<string> {
  await page.goto('/shop/products/new')
  await page.getByLabel(text.newProduct.title).fill(goods.title)
  await page.getByLabel(text.newProduct.description).fill(goods.description ?? '')
  await page.getByLabel(text.newProduct.price).fill(goods.price)
  await page.getByLabel(text.newProduct.stock).fill(`${goods.stock}`)
  await page.getByRole('button', { name: text.shop.addProduct }).click()
  const added = page.getByRole('link', { name: goods.title })
  await expect(added).toBeVisible()
  return (await added.getAttribute('href')) ?? ''
}

export async function buy(
  { page }: Person,
  product: string,
  card = text.cards.tok_success.name,
): Promise<void> {
  await page.goto(product)
  await page.getByRole('link', { name: text.product.buy }).click()
  await page.getByText(card, { exact: true }).click()
  await page.getByRole('button', { name: /^Оплатить/ }).click()
}

export async function seeOrder({ page }: Person, status: keyof typeof text.order.results): Promise<void> {
  await expect(page.getByRole('heading', { name: text.order.results[status].title })).toBeVisible({
    timeout: 30_000,
  })
}
