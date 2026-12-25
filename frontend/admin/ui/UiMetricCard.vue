<script setup>
defineProps({
  label: { type: String, required: true },
  count: { type: Number, required: true },
  tone: { type: String, default: 'neutral' },
  selected: { type: Boolean, default: undefined },
});
</script>

<template>
  <button class="ui-metric" type="button" :aria-pressed="selected">
    <span class="ui-badge" :data-tone="tone" aria-hidden="true"><slot name="icon" /></span>
    <span class="ui-values"
      >{{ label }}<strong>{{ count }}</strong></span
    >
  </button>
</template>

<style scoped>
.ui-metric {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-4);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
  color: var(--color-text-secondary);
  font: var(--font-regular) var(--text-md) / var(--line-md) var(--font-sans);
  text-align: left;
  white-space: normal;
}
.ui-metric:not(:disabled):hover {
  background: var(--color-surface-muted);
  border-color: var(--color-border-strong);
}
.ui-metric[aria-pressed='true'],
.ui-metric[aria-pressed='true']:hover {
  border-color: var(--color-primary);
}
.ui-metric:focus-visible {
  outline: none;
  box-shadow: var(--focus-ring);
}
.ui-badge {
  flex: none;
  display: grid;
  place-items: center;
  width: var(--space-7);
  height: var(--space-7);
  border-radius: var(--radius-lg);
  background: var(--color-neutral-bg);
  color: var(--color-neutral-fg);
}
.ui-badge[data-tone='warning'] {
  background: var(--color-warning-bg);
  color: var(--color-warning-fg);
}
.ui-badge[data-tone='success'] {
  background: var(--color-success-bg);
  color: var(--color-success-fg);
}
.ui-badge[data-tone='info'] {
  background: var(--color-info-bg);
  color: var(--color-info-fg);
}
.ui-badge[data-tone='danger'] {
  background: var(--color-danger-bg);
  color: var(--color-danger-fg);
}
.ui-badge :deep(svg) {
  margin: var(--space-0);
  width: var(--space-4);
  height: var(--space-4);
}
.ui-values strong {
  display: block;
  color: var(--color-text);
  font: var(--font-semibold) var(--heading-lg) / var(--line-heading-lg) var(--font-sans);
  font-variant-numeric: tabular-nums;
}
</style>
