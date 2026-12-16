const COUNTRY_CODE = '+7'
const NATIONAL_LENGTH = 10
const GROUPS = /^(\d{1,3})(\d{1,3})?(\d{1,2})?(\d{1,2})?$/

export function isPhone(phone: string): boolean {
  return /^\+7\d{10}$/.test(phone)
}

export function readPhone(text: string): string {
  const digits = text.replace(/\D/g, '')
  const national = digits.length > NATIONAL_LENGTH && /^[78]/.test(digits) ? digits.slice(1) : digits
  return national === '' ? '' : COUNTRY_CODE + national.slice(0, NATIONAL_LENGTH)
}

export function formatNational(phone: string): string {
  const groups = GROUPS.exec(phone.slice(COUNTRY_CODE.length))
  return groups === null ? '' : groups.slice(1).filter(Boolean).join(' ')
}

export function formatPhone(phone: string): string {
  return `${COUNTRY_CODE} ${formatNational(phone)}`
}
