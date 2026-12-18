<script setup lang="ts">
defineProps<{ title: string; text?: string; wholePage?: boolean }>()
</script>

<template>
  <section class="grid justify-items-start gap-2 rounded-card bg-surface p-6 sm:p-8">
    <component :is="wholePage ? 'h1' : 'h2'" class="text-lg font-semibold">{{ title }}</component>
    <p v-if="text" class="max-w-prose text-muted">{{ text }}</p>
    <div v-if="$slots.default" class="mt-2"><slot /></div>
  </section>
</template>
