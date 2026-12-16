<script setup lang="ts">
import { computed, useId } from 'vue'

const { hint, error } = defineProps<{
  label: string
  hint?: string | undefined
  error?: string | undefined
}>()

const id = useId()
const message = computed(() => error ?? hint)
const control = computed(() => ({
  id,
  'aria-invalid': error !== undefined,
  'aria-describedby': message.value === undefined ? undefined : `${id}-message`,
}))
</script>

<template>
  <div class="grid gap-1.5">
    <label :for="id" class="text-sm font-medium">{{ label }}</label>
    <slot :control="control" />
    <p
      v-if="message"
      :id="`${id}-message`"
      class="text-sm"
      :class="error ? 'text-danger' : 'text-muted'"
      :role="error ? 'alert' : undefined"
    >
      {{ message }}
    </p>
  </div>
</template>
