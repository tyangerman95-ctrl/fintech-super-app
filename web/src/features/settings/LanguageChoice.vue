<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { currentLocale, LOCALE_NAMES, LOCALES, setLocale } from '@/shared/i18n'
import ChoiceGroup from '@/shared/ui/ChoiceGroup.vue'

const { t } = useI18n()
const options = LOCALES.map((value) => ({ value, label: LOCALE_NAMES[value] }))
const selected = computed({ get: currentLocale, set: setLocale })
</script>

<template>
  <ChoiceGroup v-model="selected" :legend="t('settings.language')" :options="options" />
</template>
