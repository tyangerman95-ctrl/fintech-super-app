<script setup lang="ts">
import { Trash2 } from '@lucide/vue'
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import BaseButton from '@/shared/ui/BaseButton.vue'
import BaseDialog from '@/shared/ui/BaseDialog.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import { useForget } from './assistant'

const { t } = useI18n()
const asking = ref(false)
const { mutate, error, isPending, reset } = useForget()

function ask(): void {
  reset()
  asking.value = true
}

function forget(): void {
  mutate(undefined, { onSuccess: () => (asking.value = false) })
}
</script>

<template>
  <button
    type="button"
    class="grid size-11 shrink-0 place-items-center rounded-control text-muted hover:bg-sunken hover:text-ink"
    :aria-label="t('assistant.forget.start')"
    :title="t('assistant.forget.start')"
    @click="ask"
  >
    <Trash2 class="size-6" aria-hidden="true" />
  </button>
  <BaseDialog
    :open="asking"
    :title="t('assistant.forget.title')"
    :description="t('assistant.forget.text')"
    @close="asking = false"
  >
    <ErrorNote v-if="error" :error="error" />
    <template #actions>
      <BaseButton variant="danger" :loading="isPending" @click="forget">
        {{ t('assistant.forget.confirm') }}
      </BaseButton>
    </template>
  </BaseDialog>
</template>
