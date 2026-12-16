const STORAGE_KEY = 'return-path'

export function rememberReturnPath(path: string): void {
  sessionStorage.setItem(STORAGE_KEY, path)
}

export function takeReturnPath(): string | null {
  const path = sessionStorage.getItem(STORAGE_KEY)
  forgetReturnPath()
  return path !== null && /^\/(?![/\\])/.test(path) ? path : null
}

export function forgetReturnPath(): void {
  sessionStorage.removeItem(STORAGE_KEY)
}
