<script setup lang="ts">
import FormField from './FormField.vue'

defineOptions({ inheritAttrs: false })
defineProps<{ label: string; hint?: string }>()
const value = defineModel<string>({ required: true })
</script>

<template>
  <FormField v-slot="{ control }" :label="label" :hint="hint">
    <textarea
      v-model="value"
      v-bind="{ ...$attrs, ...control }"
      rows="4"
      class="w-full rounded-control border border-line bg-surface px-4 py-3 text-base"
    ></textarea>
  </FormField>
</template>
