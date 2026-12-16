export const CARDS = [
  'tok_success',
  'tok_insufficient_funds',
  'tok_expired_card',
  'tok_delayed',
  'tok_timeout',
] as const

export type Card = (typeof CARDS)[number]
