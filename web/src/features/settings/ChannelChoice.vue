<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import SkeletonBlock from '@/shared/ui/SkeletonBlock.vue'
import SwitchField from '@/shared/ui/SwitchField.vue'
import { CHANNELS, turnChannel, usePreferences, type PreferencesChange } from './preferences'

const emit = defineEmits<{ changed: [change: PreferencesChange] }>()
const { t } = useI18n()
const { data: preferences, error, refetch } = usePreferences()
</script>

<template>
  <fieldset class="grid gap-1">
    <legend class="mb-2 font-semibold">{{ t('settings.channels') }}</legend>
    <template v-if="preferences">
      <SwitchField
        v-for="channel in CHANNELS"
        :key="channel"
        :model-value="preferences.channels.includes(channel)"
        :label="t(`channels.${channel}`)"
        @update:model-value="emit('changed', turnChannel(channel, $event))"
      />
    </template>
    <ErrorNote v-else-if="error" :error="error" :retry="refetch" />
    <div v-else class="grid gap-3" role="status">
      <span class="sr-only">{{ t('app.loading') }}</span>
      <SkeletonBlock v-for="channel in CHANNELS" :key="channel" class="h-9" />
    </div>
    <p class="mt-2 text-sm text-muted">{{ t('settings.channelsHint') }}</p>
  </fieldset>
</template>
