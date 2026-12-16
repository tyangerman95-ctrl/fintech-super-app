import { readonly, ref } from 'vue'

const STORAGE_KEY = 'amounts-hidden'
const hidden = ref(localStorage.getItem(STORAGE_KEY) === 'true')

export const amountsHidden = readonly(hidden)

export function toggleAmounts(): void {
  hidden.value = !hidden.value
  localStorage.setItem(STORAGE_KEY, String(hidden.value))
}
