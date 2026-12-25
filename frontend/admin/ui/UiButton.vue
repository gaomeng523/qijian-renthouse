<script setup>
import { LoaderCircle } from 'lucide-vue-next';

defineProps({
  variant: { type: String, default: 'primary' },
  size: { type: String, default: 'md' },
  type: { type: String, default: 'button' },
  disabled: Boolean,
  loading: Boolean,
});
</script>

<template>
  <button
    class="ui-button"
    :data-variant="variant"
    :data-size="size"
    :type="type"
    :disabled="disabled || loading"
    :aria-busy="loading"
  >
    <LoaderCircle v-if="loading" class="ui-loader" aria-hidden="true" />
    <slot v-else name="icon" />
    <slot />
  </button>
</template>

<style scoped>
.ui-button {
  --fill: var(--color-primary);
  --hover: var(--color-primary-hover);
  --pressed: var(--color-primary-active);
  --ink: var(--color-on-primary);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: var(--space-2);
  padding: var(--space-0) var(--space-3);
  margin: var(--space-0);
  min-height: var(--control-md);
  border: 1px solid var(--stroke, transparent);
  border-radius: var(--radius-sm);
  background: var(--fill);
  color: var(--ink);
  font: var(--font-medium) var(--text-md) / var(--line-md) var(--font-sans);
  white-space: nowrap;
  cursor: pointer;
  transition: none;
  box-shadow: none;
}
.ui-button[data-size='sm'] {
  min-height: var(--control-sm);
  padding-inline: var(--space-2);
  font-size: var(--text-sm);
  line-height: var(--line-sm);
  gap: var(--space-1);
}
.ui-button[data-variant='secondary'],
.ui-button[data-variant='ghost'] {
  --ink: var(--color-text-secondary);
  --fill: transparent;
  --hover: var(--color-bg);
  --pressed: var(--color-border);
}
.ui-button[data-variant='secondary'] {
  --fill: var(--color-surface);
  --stroke: var(--color-border-strong);
}
.ui-button[data-variant='link'] {
  --fill: transparent;
  --ink: var(--color-primary);
  --hover: transparent;
  --pressed: transparent;
  padding-inline: var(--space-0);
}
.ui-button[data-variant='danger'] {
  --fill: var(--color-danger-fg);
  --ink: var(--color-surface);
  --hover: color-mix(in srgb, var(--fill) 88%, var(--color-text));
  --pressed: color-mix(in srgb, var(--fill) 76%, var(--color-text));
}
.ui-button[data-variant='danger-outline'] {
  --fill: var(--color-surface);
  --ink: var(--color-danger-fg);
  --stroke: var(--color-danger-border);
  --hover: var(--color-danger-bg);
  --pressed: var(--color-danger-border);
}
.ui-button:not(:disabled):hover {
  background: var(--hover);
}
.ui-button:not(:disabled):active {
  background: var(--pressed);
}
.ui-button[data-variant='link']:not(:disabled):hover {
  color: var(--color-primary-hover);
  text-decoration: underline;
}
.ui-button:focus-visible {
  outline: none;
  box-shadow: var(--focus-ring);
}
.ui-button:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}
.ui-button[aria-busy='true'] {
  cursor: progress;
  opacity: 1;
}
.ui-button :deep(svg) {
  width: var(--space-3);
  height: var(--space-3);
  margin: var(--space-0);
  display: block;
}
@media (prefers-reduced-motion: no-preference) {
  .ui-loader {
    animation: spin 1s linear infinite;
  }
}
@keyframes spin {
  to {
    transform: rotate(1turn);
  }
}
</style>
