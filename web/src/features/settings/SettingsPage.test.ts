import { flushPromises } from '@vue/test-utils'
import { beforeEach, describe, expect, it } from 'vitest'
import { currentLocale } from '@/shared/i18n'
import { markLanguageUnsaved } from '@/shared/i18n/unsavedLanguage'
import { toasts } from '@/shared/ui/toasts'
import { ALICE, fakeBank, type Answer, type BankRequest } from '@/testing/fakeBank'
import { openPage } from '@/testing/openPage'
import { eventually } from '@/testing/eventually'

const READ = 'GET /api/notifications/v1/preferences'
const SAVE = 'PUT /api/notifications/v1/preferences'

const saved = (requests: BankRequest[]) =>
  requests.filter(({ method }) => method === 'PUT').map(({ body }) => body)

describe('settings page', () => {
  beforeEach(() => sessionStorage.clear())

  async function open(handlers = {}, path = '/settings') {
    const requests = fakeBank(handlers)
    const opened = await openPage(path)
    const switches = () =>
      opened.page.findAll<HTMLInputElement>('input[role=switch]').map(({ element }) => element.checked)
    const turn = (index: number, on: boolean) =>
      opened.page.findAll('input[role=switch]')[index]?.setValue(on)
    const choose = (locale: string) => opened.page.get(`input[value=${locale}]`).setValue(true)
    return { ...opened, requests, switches, turn, choose }
  }

  it('saves channels at once and keeps quick changes together', async () => {
    const { page, requests, switches, turn } = await open()
    expect(switches()).toEqual([true, false, false])
    await turn(1, true)
    await turn(0, false)
    await eventually(() => expect(saved(requests)).toHaveLength(2))
    await flushPromises()
    expect(saved(requests).at(-1)).toEqual({ locale: 'ru', channels: ['SMS'] })
    expect(switches()).toEqual([false, true, false])
    page.unmount()
  })

  it('loses nothing when several settings change in the same moment', async () => {
    const { page, requests, switches } = await open()
    const [, sms, email] = page.findAll<HTMLInputElement>('input[role=switch]')
    sms?.element.click()
    email?.element.click()
    page.get<HTMLInputElement>('input[value=en]').element.click()
    await eventually(() => expect(saved(requests)).toHaveLength(3))
    await flushPromises()
    expect(saved(requests).at(-1)).toEqual({ locale: 'en', channels: ['PUSH', 'SMS', 'EMAIL'] })
    expect(switches()).toEqual([true, true, true])
    page.unmount()
  })

  it('puts the switch back when the bank did not save it', async () => {
    let works = true
    const { page, switches, turn } = await open({
      [READ]: (): Answer => (works ? [200, { locale: 'ru', channels: ['PUSH'] }] : [503, {}]),
      [SAVE]: (): Answer => [503, {}],
    })
    works = false
    await turn(2, true)
    await eventually(() => expect(toasts.value.at(-1)?.text).toContain('не сохранилась'))
    await flushPromises()
    expect(switches()).toEqual([true, false, false])
    page.unmount()
  })

  it('uses one language for the pages and the notifications', async () => {
    const { page, requests, choose } = await open()
    await choose('kk')
    await eventually(() => expect(saved(requests)).toEqual([{ locale: 'kk', channels: ['PUSH'] }]))
    expect(page.text()).toContain('Баптаулар')
    page.unmount()
  })

  it('repeats the language on the next visit when it was not saved', async () => {
    const first = await open({ [SAVE]: (): Answer => [503, {}] })
    await first.choose('en')
    await eventually(() => expect(saved(first.requests)).toHaveLength(1))
    await flushPromises()
    first.page.unmount()

    const second = await open()
    await eventually(() => expect(saved(second.requests)).toHaveLength(1))
    await flushPromises()
    second.page.unmount()

    const third = await open()
    await flushPromises()
    expect(saved(third.requests)).toHaveLength(0)
    third.page.unmount()
  })

  it('brings the saved language to a new device', async () => {
    const { page, requests } = await open({
      [READ]: (): Answer => [200, { locale: 'kk', channels: ['PUSH'] }],
    })
    await eventually(() => expect(currentLocale()).toBe('kk'))
    expect(saved(requests)).toHaveLength(0)
    page.unmount()
  })

  it('prefers the language chosen before the sign-in', async () => {
    markLanguageUnsaved()
    const { page, requests } = await open({
      [READ]: (): Answer => [200, { locale: 'kk', channels: ['SMS'] }],
    })
    await eventually(() => expect(saved(requests)).toEqual([{ locale: 'ru', channels: ['SMS'] }]))
    expect(currentLocale()).toBe('ru')
    page.unmount()
  })

  it('saves the language of a new client and works without the notification service', async () => {
    const { page, router, requests } = await open(
      {
        [SAVE]: (): Answer => [503, {}],
        'GET /v1/clients/me': (): Answer => [403, { code: 'ONBOARDING_REQUIRED' }],
        'POST /v1/clients': (): Answer => [201, ALICE],
      },
      '/',
    )
    const [phone, firstName, lastName] = page.findAll('input')
    await phone?.setValue('7010000001')
    await firstName?.setValue('Alice')
    await lastName?.setValue('Smith')
    await page.get('form').trigger('submit')
    await eventually(() => expect(saved(requests)).toEqual([{ locale: 'ru', channels: ['PUSH'] }]))
    await eventually(() => expect(router.currentRoute.value.name).toBe('home'))
    page.unmount()
  })
})
