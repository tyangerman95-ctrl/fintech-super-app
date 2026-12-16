<script setup lang="ts">
import { LogOut } from '@lucide/vue'
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { signOut, useUser } from '@/features/session/session'
import { setTheme, theme, THEMES } from '@/shared/theme/theme'
import BaseButton from '@/shared/ui/BaseButton.vue'
import ChoiceGroup from '@/shared/ui/ChoiceGroup.vue'
import LanguageChoice from './LanguageChoice.vue'

const { t } = useI18n()
const user = useUser()
const themes = computed(() => THEMES.map((value) => ({ value, label: t(`settings.themes.${value}`) })))
const selectedTheme = computed({ get: () => theme.value, set: setTheme })
</script>

<template>
  <div class="grid gap-6">
    <h1 class="text-3xl font-bold">{{ t('pages.settings') }}</h1>
    <section class="grid gap-6 rounded-card bg-surface p-6">
      <LanguageChoice />
      <ChoiceGroup v-model="selectedTheme" :legend="t('settings.theme')" :options="themes" />
    </section>
    <section class="flex flex-wrap items-center justify-between gap-4 rounded-card bg-surface p-6">
      <div>
        <h2 class="font-semibold">{{ t('settings.account') }}</h2>
        <p class="text-muted">{{ user?.username }}</p>
      </div>
      <BaseButton variant="danger" @click="signOut">
        <LogOut class="size-5" aria-hidden="true" />
        {{ t('settings.signOut') }}
      </BaseButton>
    </section>
  </div>
</template>
