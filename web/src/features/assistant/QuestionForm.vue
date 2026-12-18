<script setup lang="ts">
import { SendHorizontal } from '@lucide/vue'
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import BaseButton from '@/shared/ui/BaseButton.vue'
import { QUESTION_MAX_LENGTH } from './assistant'

const { busy, left } = defineProps<{ busy: boolean; left: number | undefined }>()
const emit = defineEmits<{ ask: [text: string] }>()
const { t } = useI18n()
const FEW_LEFT = 5
const text = ref('')

function send(): void {
  const question = text.value.trim()
  if (question === '' || busy) {
    return
  }
  emit('ask', question)
  text.value = ''
}

function sendOnEnter(event: KeyboardEvent): void {
  if (event.shiftKey || event.isComposing) {
    return
  }
  event.preventDefault()
  send()
}
</script>

<template>
  <form class="grid gap-2" @submit.prevent="send">
    <p v-if="left === 0" class="font-medium">{{ t('errors.codes.DAILY_LIMIT_REACHED') }}</p>
    <template v-else>
      <p v-if="left !== undefined && left <= FEW_LEFT" class="text-sm font-medium">
        {{ t('assistant.left', { count: left }) }}
      </p>
      <div class="flex items-end gap-2">
        <textarea
          v-model="text"
          rows="1"
          enterkeyhint="send"
          :maxlength="QUESTION_MAX_LENGTH"
          :aria-label="t('assistant.question')"
          :placeholder="t('assistant.question')"
          aria-describedby="assistant-note"
          class="field-sizing-content max-h-40 min-h-12 grow resize-none rounded-control border border-line bg-surface px-4 py-3 text-base placeholder:text-muted"
          @keydown.enter="sendOnEnter"
        ></textarea>
        <BaseButton type="submit" :loading="busy" :aria-label="t('assistant.send')" class="shrink-0 px-3.5">
          <SendHorizontal class="size-5" aria-hidden="true" />
        </BaseButton>
      </div>
    </template>
    <p id="assistant-note" class="text-xs text-muted">{{ t('assistant.note') }}</p>
  </form>
</template>
