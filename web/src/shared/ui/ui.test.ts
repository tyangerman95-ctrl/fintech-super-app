import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import { i18n } from '@/shared/i18n'
import AmountField from './AmountField.vue'
import BaseButton from './BaseButton.vue'
import TextField from './TextField.vue'

const global = { plugins: [i18n] }

describe('AmountField', () => {
  it('gives whole minor units and no value for unreadable text', async () => {
    const field = mount(AmountField, { global, props: { label: 'Сумма', currency: 'KZT', modelValue: null } })
    const input = field.get('input')

    await input.setValue('1 500,5')
    await input.setValue('1 500,555')
    expect(field.emitted('update:modelValue')).toEqual([[150_050], [null]])
    expect(input.element.value).toBe('1 500,555')
  })

  it('shows a given amount', () => {
    const field = mount(AmountField, {
      global,
      props: { label: 'Сумма', currency: 'KZT', modelValue: 150_005 },
    })
    expect(field.get('input').element.value).toBe('1500,05')
    expect(field.text()).toContain('₸')
  })

  it('shows a round amount without the fraction', () => {
    const field = mount(AmountField, {
      global,
      props: { label: 'Сумма', currency: 'KZT', modelValue: 1_000_000 },
    })
    expect(field.get('input').element.value).toBe('10000')
  })
})

describe('TextField', () => {
  it('connects the label and the error with the input', () => {
    const field = mount(TextField, {
      global,
      props: { label: 'Телефон', modelValue: '', error: 'Нужно 10 цифр' },
    })
    const input = field.get('input')
    expect(field.get('label').attributes('for')).toBe(input.attributes('id'))
    expect(input.attributes('aria-invalid')).toBe('true')
    expect(field.get('[role=alert]').attributes('id')).toBe(input.attributes('aria-describedby'))
  })
})

describe('BaseButton', () => {
  it('cannot be pressed again while loading', () => {
    const button = mount(BaseButton, { props: { loading: true }, slots: { default: 'Перевести' } })
    expect(button.attributes('disabled')).toBeDefined()
    expect(button.text()).toBe('Перевести')
  })
})
