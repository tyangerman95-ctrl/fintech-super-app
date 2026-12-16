import { mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { i18n } from '@/shared/i18n'
import { register, signIn } from './session'
import WelcomePage from './WelcomePage.vue'

vi.mock('./session', () => ({ register: vi.fn(), signIn: vi.fn() }))

describe('welcome page', () => {
  beforeEach(() => vi.clearAllMocks())

  function open() {
    const page = mount(WelcomePage, { global: { plugins: [i18n] } })
    const button = (name: 'signIn' | 'register') => page.get(`button[data-action="${name}"]`)
    return { signInButton: button('signIn'), registerButton: button('register') }
  }

  it('opens the sign-in and the registration separately', async () => {
    await open().signInButton.trigger('click')
    expect(signIn).toHaveBeenCalledOnce()
    expect(register).not.toHaveBeenCalled()

    await open().registerButton.trigger('click')
    expect(register).toHaveBeenCalledOnce()
  })

  it('leaves once and works again after the Back button', async () => {
    const { signInButton, registerButton } = open()
    await signInButton.trigger('click')
    await registerButton.trigger('click')
    expect(register).not.toHaveBeenCalled()

    window.dispatchEvent(new Event('pageshow'))
    await registerButton.trigger('click')
    expect(register).toHaveBeenCalledOnce()
  })
})
