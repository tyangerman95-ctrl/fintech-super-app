<script setup lang="ts">
import { X } from '@lucide/vue'
import {
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogOverlay,
  DialogPortal,
  DialogRoot,
  DialogTitle,
} from 'reka-ui'
import { useI18n } from 'vue-i18n'

defineProps<{ open: boolean; title: string; description?: string }>()
const emit = defineEmits<{ close: [] }>()
const { t } = useI18n()

function onOpenChange(open: boolean): void {
  if (!open) {
    emit('close')
  }
}
</script>

<template>
  <DialogRoot :open="open" @update:open="onOpenChange">
    <DialogPortal>
      <DialogOverlay class="fixed inset-0 z-40 bg-black/50" />
      <DialogContent
        class="fixed inset-x-0 bottom-0 z-50 mx-auto grid max-h-[85dvh] w-full max-w-md gap-4 overflow-y-auto rounded-t-card bg-surface p-6 pb-[max(1.5rem,env(safe-area-inset-bottom))] shadow-xl sm:inset-y-0 sm:my-auto sm:h-fit sm:rounded-card"
      >
        <header class="flex items-start justify-between gap-4">
          <DialogTitle class="text-xl font-semibold">{{ title }}</DialogTitle>
          <DialogClose
            class="-mt-2 -mr-2 grid size-11 shrink-0 place-items-center rounded-control text-muted hover:bg-sunken"
            :aria-label="t('app.close')"
          >
            <X class="size-5" aria-hidden="true" />
          </DialogClose>
        </header>
        <DialogDescription v-if="description" class="text-muted">{{ description }}</DialogDescription>
        <slot />
        <footer v-if="$slots.actions" class="grid gap-2 sm:auto-cols-fr sm:grid-flow-col">
          <slot name="actions" />
        </footer>
      </DialogContent>
    </DialogPortal>
  </DialogRoot>
</template>
