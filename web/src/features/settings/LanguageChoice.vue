<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { currentLocale, LOCALE_NAMES, LOCALES, setLocale, type Locale } from '@/shared/i18n'
import { markLanguageUnsaved } from '@/shared/i18n/unsavedLanguage'
import ChoiceGroup from '@/shared/ui/ChoiceGroup.vue'

const emit = defineEmits<{ chosen: [locale: Locale] }>()
const { t } = useI18n()
const options = LOCALES.map((value) => ({ value, label: LOCALE_NAMES[value] }))
const selected = computed({ get: currentLocale, set: choose })

function choose(locale: Locale): void {
  setLocale(locale)
  markLanguageUnsaved()
  emit('chosen', locale)
}
</script>

<template>
  <ChoiceGroup v-model="selected" :legend="t('settings.language')" :options="options" />
</template>
