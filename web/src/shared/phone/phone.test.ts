import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import { nextTick } from 'vue'
import PhoneField from '@/shared/ui/PhoneField.vue'
import { formatNational, formatPhone, isPhone, readPhone } from './phone'

describe('phone', () => {
  it('reads a number in any usual form', () => {
    for (const text of ['701 123 45 67', '8 (701) 123-45-67', '+7 701 123 45 67', '7011234567']) {
      expect(readPhone(text)).toBe('+77011234567')
    }
    expect(readPhone('701')).toBe('+7701')
    expect(readPhone('abc')).toBe('')
  })

  it('accepts only a full number', () => {
    expect(isPhone('+77011234567')).toBe(true)
    expect(isPhone('+7701123456')).toBe(false)
    expect(isPhone('')).toBe(false)
  })

  it('shows digits in groups', () => {
    expect(formatPhone('+77011234567')).toBe('+7 701 123 45 67')
    expect(formatNational('+770112')).toBe('701 12')
    expect(formatNational('')).toBe('')
  })
})

describe('PhoneField', () => {
  it('formats while typing and keeps the caret next to the changed digit', async () => {
    const field = mount(PhoneField, {
      attachTo: document.body,
      props: {
        label: 'Телефон',
        modelValue: '+77011234567',
        'onUpdate:modelValue': (phone: string) => field.setProps({ modelValue: phone }),
      },
    })
    const input = field.get('input')
    expect(input.element.value).toBe('701 123 45 67')

    input.element.value = '701 13 45 67'
    input.element.setSelectionRange(5, 5)
    await input.trigger('input')
    await nextTick()

    expect(field.emitted('update:modelValue')).toEqual([['+7701134567']])
    expect(input.element.value).toBe('701 134 56 7')
    expect(input.element.selectionStart).toBe(5)
    field.unmount()
  })
})
