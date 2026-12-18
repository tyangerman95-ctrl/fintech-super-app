import { readonly, ref } from 'vue'

const STORAGE_KEY = 'amounts-hidden'
const hidden = ref(localStorage.getItem(STORAGE_KEY) === 'true')

const AMOUNT_IN_TEXT = /\d[\d\s.,]*\s(?=[₸$€₽]|[A-Z]{3}(?![A-Z]))/g

const ACCOUNT_OR_NUMBER = /•• [\dA-F]{4}|\d[\d.,\u0020\u00a0\u202f]*\d|\d/g

export const amountsHidden = readonly(hidden)

export function toggleAmounts(): void {
  hidden.value = !hidden.value
  localStorage.setItem(STORAGE_KEY, String(hidden.value))
}

export function concealAmounts(text: string): string {
  return text.replace(AMOUNT_IN_TEXT, '••••\u00a0')
}

export function concealNumbers(text: string): string {
  return text.replace(ACCOUNT_OR_NUMBER, (found) => (found.startsWith('•') ? found : '••••'))
}
