import { QueryClient, VueQueryPlugin } from '@tanstack/vue-query'
import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { createMemoryHistory, RouterView } from 'vue-router'
import { createAppRouter } from '@/app/router'
import { i18n } from '@/shared/i18n'

export async function openPage(path: string) {
  i18n.global.locale.value = 'ru'
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  const router = createAppRouter(queryClient, createMemoryHistory())
  await router.push(path)
  const page = mount(RouterView, {
    attachTo: document.body,
    global: { plugins: [i18n, router, [VueQueryPlugin, { queryClient }]] },
  })
  await flushPromises()
  return { page, router }
}

export function buttonWith(page: VueWrapper, text: string) {
  const found = page.findAll('button').find((button) => button.text().includes(text))
  if (!found) {
    throw new Error(`There is no button "${text}"`)
  }
  return found
}
