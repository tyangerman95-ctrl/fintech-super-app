<script setup lang="ts">
import { useQueryClient } from '@tanstack/vue-query'
import { Bell, House, MessageCircleQuestionMark, Send, Settings, ShoppingBag } from '@lucide/vue'
import { computed, nextTick, useTemplateRef, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { RouterLink, RouterView, useRoute } from 'vue-router'
import { useAssistantStatus } from '@/features/assistant/assistant'
import IdleGuard from '@/features/session/IdleGuard.vue'
import { syncLanguage } from '@/features/settings/languageSync'
import ShanyrakMark from '@/shared/ui/ShanyrakMark.vue'

const { t } = useI18n()
const route = useRoute()
const content = useTemplateRef('content')

const { data: assistant } = useAssistantStatus()

const sections = [
  { to: '/', title: 'home', icon: House, inside: ['/accounts'] },
  { to: '/transfer', title: 'transfer', icon: Send, inside: ['/transfer'] },
  { to: '/market', title: 'market', icon: ShoppingBag, inside: ['/market', '/shop'] },
  { to: '/assistant', title: 'assistant', icon: MessageCircleQuestionMark, inside: [] },
  { to: '/notifications', title: 'notifications', icon: Bell, inside: [] },
  { to: '/settings', title: 'settings', icon: Settings, inside: [] },
] as const

const available = computed(() =>
  sections.filter(({ title }) => title !== 'assistant' || assistant.value?.enabled),
)

function isOpen({ to, inside }: (typeof sections)[number]): boolean {
  return route.path === to || inside.some((path) => route.path.startsWith(path))
}

void syncLanguage(useQueryClient())

watch(
  () => route.path,
  async () => {
    await nextTick()
    content.value?.focus({ preventScroll: true })
  },
)
</script>

<template>
  <a
    href="#content"
    class="sr-only z-50 rounded-control bg-brand px-4 py-3 text-on-brand focus:not-sr-only focus:fixed focus:top-2 focus:left-2"
  >
    {{ t('app.skipToContent') }}
  </a>
  <div class="min-h-dvh md:grid md:grid-cols-[15rem_1fr]">
    <nav
      :aria-label="t('app.navigation')"
      class="fixed inset-x-0 bottom-0 z-30 border-t border-line bg-surface pb-[env(safe-area-inset-bottom)] md:sticky md:top-0 md:h-dvh md:border-t-0 md:border-r md:p-4"
    >
      <div class="mb-6 hidden items-center gap-3 px-3 pt-2 text-brand md:flex">
        <ShanyrakMark class="size-8" />
        <span class="text-lg font-bold text-ink">FinTech</span>
      </div>
      <ul class="flex md:grid md:gap-1">
        <li
          v-for="section in available"
          :key="section.to"
          class="flex-auto"
          :class="{ 'max-md:hidden': section.title === 'assistant' }"
        >
          <RouterLink
            :to="section.to"
            :data-open="isOpen(section) || undefined"
            class="flex min-h-16 flex-col items-center justify-center gap-1 text-xs font-medium text-muted hover:text-ink data-open:text-brand md:min-h-12 md:flex-row md:justify-start md:gap-3 md:rounded-control md:px-3 md:text-base md:data-open:bg-brand-soft"
          >
            <component :is="section.icon" class="size-6 md:size-5" aria-hidden="true" />
            {{ t(`pages.${section.title}`) }}
          </RouterLink>
        </li>
      </ul>
    </nav>
    <main
      id="content"
      ref="content"
      tabindex="-1"
      class="mx-auto w-full max-w-3xl p-4 pb-28 outline-none sm:p-6 md:p-10"
    >
      <RouterView />
    </main>
  </div>
  <IdleGuard />
</template>
