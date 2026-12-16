import { ref, watchEffect } from 'vue'

export const THEMES = ['system', 'light', 'dark'] as const
export type Theme = (typeof THEMES)[number]

const STORAGE_KEY = 'theme'
const systemDark = matchMedia('(prefers-color-scheme: dark)')

const stored = localStorage.getItem(STORAGE_KEY)
export const theme = ref<Theme>(THEMES.find((known) => known === stored) ?? 'system')
const deviceIsDark = ref(systemDark.matches)

systemDark.addEventListener('change', (event) => {
  deviceIsDark.value = event.matches
})

export function applyTheme(): void {
  watchEffect(() => {
    const dark = theme.value === 'dark' || (theme.value === 'system' && deviceIsDark.value)
    document.documentElement.dataset.theme = dark ? 'dark' : 'light'
  })
}

export function setTheme(next: Theme): void {
  theme.value = next
  localStorage.setItem(STORAGE_KEY, next)
}
