import { nextTick } from 'vue'

export async function focusFirstError(event: Event): Promise<void> {
  const form = event.target as HTMLFormElement
  await nextTick()
  form.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus()
}
