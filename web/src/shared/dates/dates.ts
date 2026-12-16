import { formattingLocale } from '@/shared/i18n/formatting'

const DAY_MS = 86_400_000

const KAZAKH_DAYS = ['Бүгін', 'Кеше']
const KAZAKH_MONTHS = [
  'қаңтар',
  'ақпан',
  'наурыз',
  'сәуір',
  'мамыр',
  'маусым',
  'шілде',
  'тамыз',
  'қыркүйек',
  'қазан',
  'қараша',
  'желтоқсан',
]

function startOfDay(date: Date): number {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate()).getTime()
}

function recentDay(daysAgo: number, locale: string): string | undefined {
  if (daysAgo !== 0 && daysAgo !== 1) {
    return undefined
  }
  if (locale === 'kk') {
    return KAZAKH_DAYS[daysAgo]
  }
  const name = new Intl.RelativeTimeFormat(locale, { numeric: 'auto' }).format(-daysAgo, 'day')
  return name.charAt(0).toLocaleUpperCase(locale) + name.slice(1)
}

function calendarDay(date: Date, locale: string, withYear: boolean): string {
  if (locale === 'kk') {
    const day = `${date.getDate()} ${KAZAKH_MONTHS[date.getMonth()]}`
    return withYear ? `${date.getFullYear()} ж. ${day}` : day
  }
  return new Intl.DateTimeFormat(locale, {
    day: 'numeric',
    month: 'long',
    ...(withYear ? { year: 'numeric' } : {}),
  }).format(date)
}

export function dayTitle(moment: string, locale: string, now = new Date()): string {
  const date = new Date(moment)
  const daysAgo = Math.round((startOfDay(now) - startOfDay(date)) / DAY_MS)
  return recentDay(daysAgo, locale) ?? calendarDay(date, locale, date.getFullYear() !== now.getFullYear())
}

export interface Day<Item> {
  title: string
  items: Item[]
}

export function groupByDay<Item>(
  items: Item[],
  momentOf: (item: Item) => string,
  locale: string,
  now = new Date(),
): Day<Item>[] {
  const days: Day<Item>[] = []
  for (const item of items) {
    const title = dayTitle(momentOf(item), locale, now)
    const last = days.at(-1)
    if (last?.title === title) {
      last.items.push(item)
    } else {
      days.push({ title, items: [item] })
    }
  }
  return days
}

export function timeOfDay(moment: string, locale: string): string {
  return new Intl.DateTimeFormat(formattingLocale(locale), { hour: '2-digit', minute: '2-digit' }).format(
    new Date(moment),
  )
}

export function dateAndTime(moment: string, locale: string): string {
  return `${calendarDay(new Date(moment), locale, true)}, ${timeOfDay(moment, locale)}`
}
