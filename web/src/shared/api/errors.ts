import type { components as Assistant } from './generated/assistant'
import type { components as Bank } from './generated/bank'
import type { components as Marketplace } from './generated/marketplace'

export type ErrorCode =
  | NonNullable<Assistant['schemas']['Problem']['code']>
  | NonNullable<Bank['schemas']['Problem']['code']>
  | NonNullable<Marketplace['schemas']['Problem']['code']>

export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: ErrorCode | undefined,
    detail?: string,
  ) {
    super(detail ?? `Request failed with status ${status}`)
    this.name = 'ApiError'
  }

  get mayHaveBeenProcessed(): boolean {
    return (
      this.status === NETWORK_FAILURE ||
      this.status === 401 ||
      this.status === 408 ||
      this.status === 429 ||
      this.status >= 500 ||
      this.code === 'REQUEST_IN_PROGRESS'
    )
  }
}

export const NETWORK_FAILURE = 0

export async function readProblem(response: Response): Promise<ApiError> {
  const problem: unknown = await response
    .clone()
    .json()
    .catch(() => undefined)
  if (typeof problem !== 'object' || problem === null) {
    return new ApiError(response.status, undefined)
  }
  const { code, detail } = problem as { code?: ErrorCode; detail?: string }
  return new ApiError(response.status, code, detail)
}
