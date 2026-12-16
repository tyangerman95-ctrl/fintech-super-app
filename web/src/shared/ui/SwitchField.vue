<script setup lang="ts">
defineProps<{ label: string }>()
const on = defineModel<boolean>({ required: true })
</script>

<template>
  <label class="relative flex min-h-12 cursor-pointer items-center justify-between gap-4">
    {{ label }}
    <input v-model="on" type="checkbox" role="switch" class="peer sr-only" />
    <span
      aria-hidden="true"
      class="h-8 w-13 shrink-0 rounded-full bg-muted p-1 transition-colors peer-checked:bg-brand peer-checked:*:translate-x-5 peer-focus-visible:outline-2 peer-focus-visible:outline-offset-2 peer-focus-visible:outline-brand motion-reduce:transition-none"
    >
      <span class="block size-6 rounded-full bg-surface transition-transform motion-reduce:transition-none" />
    </span>
  </label>
</template>
