export function readCookie(name: string): string | undefined {
  const prefix = `${name}=`
  const pair = document.cookie.split('; ').find((cookie) => cookie.startsWith(prefix))
  return pair === undefined ? undefined : decodeURIComponent(pair.slice(prefix.length))
}

export function csrfToken(): string {
  return readCookie('XSRF-TOKEN') ?? ''
}
