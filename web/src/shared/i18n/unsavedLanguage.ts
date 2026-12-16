const STORAGE_KEY = 'language-unsaved'

export function markLanguageUnsaved(): void {
  sessionStorage.setItem(STORAGE_KEY, 'true')
}

export function isLanguageUnsaved(): boolean {
  return sessionStorage.getItem(STORAGE_KEY) !== null
}

export function forgetUnsavedLanguage(): void {
  sessionStorage.removeItem(STORAGE_KEY)
}
