import { readonly, ref } from 'vue'

export interface Toast {
  id: number
  tone: 'success' | 'error'
  text: string
}

const LIFETIME_MS = 6_000
const items = ref<Toast[]>([])
let nextId = 1

export const toasts = readonly(items)

export function showToast(tone: Toast['tone'], text: string): void {
  const id = nextId++
  items.value.push({ id, tone, text })
  setTimeout(() => dismissToast(id), LIFETIME_MS)
}

export function dismissToast(id: number): void {
  items.value = items.value.filter((toast) => toast.id !== id)
}
