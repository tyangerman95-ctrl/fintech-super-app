import { flushPromises, type VueWrapper } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { fakeBank, type Answer, type Handlers } from '@/testing/fakeBank'
import { buttonWith, openPage } from '@/testing/openPage'
import type { AnsweredQuestion } from './assistant'
import { eventually } from '@/testing/eventually'

const API = '/api/assistant/v1'
const STATUS = `GET ${API}/status`
const ASK = `POST ${API}/questions`
const READ = `GET ${API}/questions`
const FORGET = `DELETE ${API}/questions`

const answered = (id: string, text: string, answer: string, askedAt = new Date().toISOString()) =>
  ({ id, text, answer, askedAt }) satisfies AnsweredQuestion

const nothingAsked: Handlers = { [READ]: () => [200, { questions: [], nextBefore: null }] }

const asked = (requests: ReturnType<typeof fakeBank>) =>
  requests.filter(({ method, path }) => `${method} ${path}` === ASK)

async function type(page: VueWrapper, text: string) {
  await page.get('textarea').setValue(text)
  await page.get('textarea').trigger('keydown', { key: 'Enter' })
  await flushPromises()
}

describe('assistant page', () => {
  beforeEach(() => sessionStorage.clear())
  afterEach(() => {
    vi.useRealTimers()
    document.body.innerHTML = ''
  })

  it('asks a ready-made question and shows the answer', async () => {
    let reply: (answer: Answer) => void = () => undefined
    const requests = fakeBank({
      ...nothingAsked,
      [ASK]: () => new Promise<Answer>((resolve) => (reply = resolve)),
    })
    const { page } = await openPage('/assistant')
    await buttonWith(page, 'Сколько у меня денег?').trigger('click')
    await flushPromises()
    expect(page.text()).toContain('Помощник думает')
    expect(document.activeElement?.textContent).toContain('Сколько у меня денег?')
    expect(page.text()).not.toContain('О чём рассказать?')

    reply([201, answered('q1', 'Сколько у меня денег?', 'На счёте •• AAAA 9 000 ₸')])
    await flushPromises()
    expect(page.text()).toContain('На счёте •• AAAA 9 000 ₸')
    expect(page.get('[role=status]').text()).toContain('9 000 ₸')
    expect(page.text()).not.toContain('Помощник думает')
    expect(asked(requests)).toHaveLength(1)
    expect(asked(requests)[0]?.body).toEqual({ text: 'Сколько у меня денег?', language: 'ru' })
    expect(asked(requests)[0]?.key).toBeTruthy()
    page.unmount()
  })

  it('keeps the order of the conversation and loads older questions', async () => {
    const pages = [
      {
        questions: [answered('q3', 'третий', 'ответ 3'), answered('q2', 'второй', 'ответ 2')],
        nextBefore: 'q2',
      },
      { questions: [answered('q1', 'первый', 'ответ 1', '2025-01-05T08:00:00Z')], nextBefore: null },
    ]
    fakeBank({ [READ]: () => [200, pages.shift()] })
    const { page } = await openPage('/assistant')
    expect(page.text()).toMatch(/второй.*третий/s)

    await buttonWith(page, 'Показать ещё').trigger('click')
    await flushPromises()
    expect(page.text()).toMatch(/2025.*первый.*Сегодня.*второй.*третий/s)
    page.unmount()
  })

  it('hides every number on request', async () => {
    fakeBank({
      [READ]: () => [200, { questions: [answered('q1', 'Было 500?', 'Было 1 500 теңге')], nextBefore: null }],
    })
    const { page } = await openPage('/assistant')
    await page.get('button[aria-pressed]').trigger('click')
    expect(page.text()).toContain('Было •••• теңге')
    expect(page.text()).not.toContain('500')
    await page.get('button[aria-pressed]').trigger('click')
    page.unmount()
  })

  it('does not spend the quota on repeats and repeats with the same key when asked', async () => {
    const replies: Answer[] = [
      [503, { status: 503, code: 'ASSISTANT_BUSY' }],
      [201, answered('q1', 'Сколько?', 'Много')],
    ]
    const requests = fakeBank({ ...nothingAsked, [ASK]: () => replies.shift() ?? 'lost' })
    const { page } = await openPage('/assistant')
    await type(page, ' Сколько? ')
    expect(page.text()).toContain('Помощник сейчас занят')
    expect(page.text()).toContain('Сколько?')
    expect(asked(requests)).toHaveLength(1)

    await buttonWith(page, 'Повторить').trigger('click')
    await flushPromises()
    expect(page.text()).toContain('Много')
    expect(page.text()).not.toContain('Помощник сейчас занят')
    expect(asked(requests)[1]?.key).toBe(asked(requests)[0]?.key)
    page.unmount()
  })

  it('waits for an answer that is being prepared', async () => {
    const replies: Answer[] = [
      [409, { status: 409, code: 'REQUEST_IN_PROGRESS' }],
      [201, answered('q1', 'Сколько?', 'Много')],
    ]
    const requests = fakeBank({ ...nothingAsked, [ASK]: () => replies.shift() ?? 'lost' })
    const { page } = await openPage('/assistant')
    vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] })
    await page.get('textarea').setValue('Сколько?')
    await page.get('form').trigger('submit')
    await vi.advanceTimersByTimeAsync(1_000)
    expect(page.text()).toContain('Помощник думает')

    await vi.advanceTimersByTimeAsync(1_500)
    expect(page.text()).toContain('Много')
    expect(new Set(asked(requests).map(({ key }) => key)).size).toBe(1)
    page.unmount()
  })

  it('offers no repeat when it cannot help', async () => {
    fakeBank({ ...nothingAsked, [ASK]: () => [422, { status: 422, code: 'ANSWER_BLOCKED' }] })
    const { page } = await openPage('/assistant')
    await type(page, 'Вопрос')
    expect(page.text()).toContain('Спросите иначе')
    expect(page.text()).not.toContain('Повторить')
    page.unmount()
  })

  it('warns when few questions are left and stops at the limit', async () => {
    let left = 1
    fakeBank({
      ...nothingAsked,
      [STATUS]: () => [200, { enabled: true, questionsLeftToday: left }],
      [ASK]: () => {
        left = 0
        return [201, answered('q1', 'Вопрос', 'Ответ')]
      },
    })
    const { page } = await openPage('/assistant')
    expect(page.text()).toContain('Осталось вопросов на сегодня: 1')
    await type(page, 'Вопрос')
    expect(page.text()).toContain('Ответ')
    expect(page.text()).toContain('На сегодня вопросы закончились')
    expect(page.find('textarea').exists()).toBe(false)
    page.unmount()
  })

  it('keeps waiting when the user looks at another page', async () => {
    let reply: (answer: Answer) => void = () => undefined
    fakeBank({ ...nothingAsked, [ASK]: () => new Promise<Answer>((resolve) => (reply = resolve)) })
    const { page, router } = await openPage('/assistant')
    await type(page, 'Сколько?')
    await router.push('/settings')
    await flushPromises()
    await router.push('/assistant')
    await flushPromises()
    expect(page.text()).toContain('Помощник думает')

    reply([201, answered('q1', 'Сколько?', 'Много')])
    await flushPromises()
    expect(page.text()).toContain('Много')
    page.unmount()
  })

  it('starts a new line instead of sending with Shift', async () => {
    const requests = fakeBank(nothingAsked)
    const { page } = await openPage('/assistant')
    await page.get('textarea').setValue('Сколько?')
    await page.get('textarea').trigger('keydown', { key: 'Enter', shiftKey: true })
    await page.get('textarea').setValue('   ')
    await page.get('textarea').trigger('keydown', { key: 'Enter' })
    expect(asked(requests)).toHaveLength(0)
    page.unmount()
  })

  it('forgets the conversation after a confirmation', async () => {
    let questions = [answered('q1', 'Сколько?', 'Много')]
    const requests = fakeBank({
      [READ]: () => [200, { questions, nextBefore: null }],
      [FORGET]: () => {
        questions = []
        return [204, null]
      },
    })
    const { page } = await openPage('/assistant')
    await page.get('button[aria-label="Очистить переписку"]').trigger('click')
    await flushPromises()
    expect(requests.some(({ method }) => method === 'DELETE')).toBe(false)
    document.querySelector<HTMLButtonElement>('[role=dialog] footer button')?.click()
    await eventually(() => expect(page.text()).toContain('О чём рассказать?'))
    expect(page.text()).not.toContain('Много')
    expect(document.querySelector('[role=dialog]')).toBeNull()
    page.unmount()
  })

  it('is offered on the home page only when it is turned on', async () => {
    const statement = { accountId: 'a', lines: [], nextBefore: null }
    let enabled = true
    fakeBank({
      [STATUS]: () => [200, { enabled, questionsLeftToday: 20 }],
      'GET /v1/accounts/0197c0de-0000-7000-8000-00000000aaaa/statement': () => [200, statement],
      ...nothingAsked,
    })
    const on = await openPage('/')
    expect(on.page.text()).toContain('Спросите о своих деньгах')
    expect(on.page.get('nav').text()).toContain('Помощник')
    on.page.unmount()

    enabled = false
    const off = await openPage('/')
    expect(off.page.text()).not.toContain('Спросите о своих деньгах')
    expect(off.page.get('nav').text()).not.toContain('Помощник')
    await off.router.push('/assistant')
    await flushPromises()
    expect(off.page.text()).toContain('Помощник сейчас выключен')
    expect(off.page.find('textarea').exists()).toBe(false)
    off.page.unmount()
  })
})
