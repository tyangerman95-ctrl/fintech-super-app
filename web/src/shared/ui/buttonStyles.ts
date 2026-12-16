export type ButtonVariant = 'primary' | 'secondary' | 'quiet' | 'danger'

export const buttonBase =
  'relative inline-flex min-h-12 items-center justify-center gap-2 rounded-control px-5 text-center font-semibold transition-colors'

export const buttonVariants: Record<ButtonVariant, string> = {
  primary: 'bg-brand text-on-brand hover:bg-brand-hover',
  secondary: 'bg-sunken text-ink hover:bg-line dark:bg-line dark:hover:brightness-110',
  quiet: 'text-brand hover:bg-brand-soft',
  danger: 'bg-danger-soft text-danger hover:brightness-95',
}
