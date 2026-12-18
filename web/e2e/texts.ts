import { ru } from '../src/shared/i18n/ru'

export const text = ru

export function filled(template: string, values: Record<string, string | number>): string {
  return Object.entries(values).reduce(
    (result, [name, value]) => result.replace(`{${name}}`, `${value}`),
    template,
  )
}
