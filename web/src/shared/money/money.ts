import { formattingLocale } from '@/shared/i18n/formatting'

export interface Money {
  amount: number
  currency: string
}

const formatters = new Map<string, Intl.NumberFormat>()

function formatter(currency: string, locale: string): Intl.NumberFormat {
  const key = `${locale}:${currency}`
  let found = formatters.get(key)
  if (!found) {
    found = new Intl.NumberFormat(formattingLocale(locale), {
      style: 'currency',
      currency,
      currencyDisplay: 'narrowSymbol',
      trailingZeroDisplay: 'stripIfInteger',
    })
    formatters.set(key, found)
  }
  return found
}

export function fractionDigits(currency: string): number {
  return formatter(currency, 'en').resolvedOptions().maximumFractionDigits ?? 2
}

export function toDecimal(amount: number, digits: number): `${number}` {
  if (!Number.isSafeInteger(amount)) {
    throw new RangeError('An amount is a safe integer number of minor units')
  }
  const sign = amount < 0 ? '-' : ''
  const units = Math.abs(amount)
    .toString()
    .padStart(digits + 1, '0')
  const whole = units.slice(0, units.length - digits)
  const fraction = units.slice(units.length - digits)
  return `${sign}${whole}${digits > 0 ? `.${fraction}` : ''}` as `${number}`
}

export function formatMoney({ amount, currency }: Money, locale: string): string {
  return formatter(currency, locale).format(toDecimal(amount, fractionDigits(currency)))
}

export function parseAmount(text: string, currency: string): number | null {
  const digits = fractionDigits(currency)
  const match = /^(\d+)(?:[.,](\d*))?$/.exec(text.replace(/\s/g, ''))
  if (!match) {
    return null
  }
  const [, whole = '', fraction = ''] = match
  if (fraction.length > digits) {
    return null
  }
  const amount = Number(whole + fraction.padEnd(digits, '0'))
  return Number.isSafeInteger(amount) ? amount : null
}

export function currencySymbol(currency: string): string {
  return formatter(currency, 'en')
    .formatToParts(0)
    .filter((part) => part.type === 'currency')
    .map((part) => part.value)
    .join('')
}
