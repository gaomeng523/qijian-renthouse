<script setup>
defineProps({
  tone: { type: String, default: 'neutral' },
  dot: Boolean,
});
</script>

<template>
  <span class="ui-status" :data-tone="tone">
    <span v-if="dot" aria-hidden="true" class="ui-dot">●</span><slot />
  </span>
</template>

<style scoped>
.ui-status {
  display: inline-flex;
  vertical-align: middle;
  align-items: center;
  gap: var(--space-1);
  white-space: nowrap;
  font: var(--font-medium) var(--text-sm) / var(--line-sm) var(--font-sans);
  padding: var(--space-1) var(--space-2);
  border-radius: var(--radius-sm);
  border: 1px solid var(--color-neutral-border);
  color: var(--color-neutral-fg);
  background: var(--color-neutral-bg);
}
.ui-dot {
  transform: scale(0.65);
}
.ui-status[data-tone='success'] {
  color: var(--color-success-fg);
  background: var(--color-success-bg);
  border-color: var(--color-success-border);
}
.ui-status[data-tone='warning'] {
  color: var(--color-warning-fg);
  background: var(--color-warning-bg);
  border-color: var(--color-warning-border);
}
.ui-status[data-tone='danger'] {
  color: var(--color-danger-fg);
  background: var(--color-danger-bg);
  border-color: var(--color-danger-border);
}
.ui-status[data-tone='info'] {
  color: var(--color-info-fg);
  background: var(--color-info-bg);
  border-color: var(--color-info-border);
}
</style>
