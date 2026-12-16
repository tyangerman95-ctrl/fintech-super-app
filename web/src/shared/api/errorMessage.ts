import { i18n } from '@/shared/i18n'
import { OutcomeUnknownError } from '@/shared/idempotency/operation'
import { ApiError, NETWORK_FAILURE } from './errors'

export function errorMessage(error: unknown): string {
  const { t, te } = i18n.global
  if (error instanceof OutcomeUnknownError) {
    return t('errors.unknownOutcome')
  }
  if (!(error instanceof ApiError)) {
    return t('errors.unexpected')
  }
  if (error.code !== undefined && te(`errors.codes.${error.code}`)) {
    return t(`errors.codes.${error.code}`)
  }
  if (error.status === NETWORK_FAILURE) {
    return t('errors.network')
  }
  if (error.status === 429) {
    return t('errors.tooManyRequests')
  }
  return error.status >= 500 ? t('errors.codes.SERVICE_UNAVAILABLE') : t('errors.unexpected')
}
