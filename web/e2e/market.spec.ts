import { expectBalance, becomeClient, expect, openAccount, test } from './people'
import { addProduct, buy, openShop, seeOrder } from './shop'
import { filled, text } from './texts'

test('a buyer pays by card and the seller gets the money after the receipt', async ({ meet }) => {
  const seller = await meet({ firstName: 'Марат' })
  const buyer = await meet({ screen: 'phone' })
  await becomeClient(seller)
  await openAccount(seller)
  await openShop(seller, 'Дом и чай')
  const teapot = await addProduct(seller, { title: 'Чайник на два литра', price: '12000', stock: 5 })

  await buy(buyer, teapot)
  await seeOrder(buyer, 'PAID')
  await seller.page.goto('/')
  await expectBalance(seller.page, '0 ₸')
  await seller.page.goto('/shop/orders')
  await expect(seller.page.getByText(text.orders.statuses.seller.PAID)).toBeVisible()

  await buyer.page.getByRole('button', { name: text.order.receipt.start }).click()
  await buyer.page.getByRole('button', { name: text.order.receipt.confirm }).click()
  await seeOrder(buyer, 'COMPLETED')
  await seller.page.goto('/')
  await expectBalance(seller.page, '12 000 ₸')
  await seller.page.goto(teapot)
  await expect(seller.page.getByText(filled(text.product.inStock, { count: 4 }))).toBeVisible()
})

test('a declined card can be replaced and the money can be returned', async ({ meet }) => {
  const seller = await meet({ firstName: 'Марат' })
  const buyer = await meet()
  await becomeClient(seller)
  await openAccount(seller)
  await openShop(seller, 'Дом и чай')
  const lamp = await addProduct(seller, { title: 'Настольная лампа', price: '8500', stock: 1 })

  await buy(buyer, lamp, text.cards.tok_insufficient_funds.name)
  await seeOrder(buyer, 'FAILED')
  await buyer.page.getByRole('link', { name: text.order.payAgain }).click()
  await buyer.page.getByRole('button', { name: /^Оплатить/ }).click()
  await seeOrder(buyer, 'PAID')
  await seller.page.goto(lamp)
  await expect(seller.page.getByText(text.product.soldOut)).toBeVisible()

  await buyer.page.getByRole('button', { name: text.order.refund.start }).click()
  await buyer.page.getByRole('button', { name: text.order.refund.confirm }).click()
  await seeOrder(buyer, 'REFUNDED')
  await seller.page.goto(lamp)
  await expect(seller.page.getByText(filled(text.product.inStock, { count: 1 }))).toBeVisible()
  await seller.page.goto('/')
  await expectBalance(seller.page, '0 ₸')
})
