import { flushPromises } from '@vue/test-utils'
import { beforeEach, describe, expect, it } from 'vitest'
import { ALICE, fakeBank, type Answer } from '@/testing/fakeBank'
import { openPage } from '@/testing/openPage'
import { eventually } from '@/testing/eventually'

const NOT_A_CLIENT: Answer = [403, { code: 'ONBOARDING_REQUIRED' }]

describe('onboarding', () => {
  beforeEach(() => sessionStorage.clear())

  async function open(onboard: () => Answer) {
    const requests = fakeBank({ 'GET /v1/clients/me': () => NOT_A_CLIENT, 'POST /v1/clients': onboard })
    const opened = await openPage('/transfer')
    const [phone, firstName, lastName] = opened.page.findAll('input')
    if (!phone || !firstName || !lastName) {
      throw new Error('The form must have three fields')
    }
    const sent = () => requests.filter(({ method }) => method === 'POST')
    return { ...opened, phone, firstName, lastName, sent }
  }

  it('meets a new user on the way to any bank page', async () => {
    const { router, page } = await open(() => [201, ALICE])
    expect(router.currentRoute.value.name).toBe('onboarding')
    page.unmount()
  })

  it('does not send an unfinished form and points to the first mistake', async () => {
    const { page, phone, sent } = await open(() => [201, ALICE])
    await phone.setValue('701')
    await page.get('form').trigger('submit')
    await flushPromises()
    expect(sent()).toHaveLength(0)
    expect(page.findAll('[role=alert]')).toHaveLength(3)
    expect(document.activeElement).toBe(phone.element)
    page.unmount()
  })

  it('lets a new client in', async () => {
    const { page, router, phone, firstName, lastName, sent } = await open(() => [201, ALICE])
    await phone.setValue('8 701 000 00 01')
    await firstName.setValue(' Alice ')
    await lastName.setValue('Smith')
    await page.get('form').trigger('submit')
    await eventually(() => expect(router.currentRoute.value.name).toBe('home'))
    expect(sent()[0]).toMatchObject({
      body: { phone: '+77010000001', firstName: 'Alice', lastName: 'Smith' },
    })
    expect(sent()[0]?.key).toBeTruthy()
    page.unmount()
  })

  it('marks a phone number of another client until it is changed', async () => {
    const { page, phone, firstName, lastName } = await open(() => [409, { code: 'PHONE_ALREADY_REGISTERED' }])
    await phone.setValue('7010000002')
    await firstName.setValue('Alice')
    await lastName.setValue('Smith')
    await page.get('form').trigger('submit')
    await eventually(() => expect(page.text()).toContain('принадлежит другому клиенту'))
    await phone.setValue('7010000003')
    expect(page.text()).not.toContain('принадлежит другому клиенту')
    page.unmount()
  })
})
