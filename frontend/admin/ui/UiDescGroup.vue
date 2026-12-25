<script setup>
import { computed } from 'vue';

const props = defineProps({
  title: { type: String, required: true },
  items: { type: Array, default: () => [] },
});
const visible = computed(() => props.items.filter(({ value }) => value != null && value !== ''));
</script>

<template>
  <section v-if="visible.length || $slots.default" class="ui-group">
    <h3><slot name="icon" />{{ title }}</h3>
    <dl v-if="visible.length">
      <template v-for="item in visible" :key="item.key ?? item.label">
        <dt>{{ item.label }}</dt>
        <dd :class="{ 'ui-mono': item.mono, 'ui-number': item.numeric }">{{ item.value }}</dd>
      </template>
    </dl>
    <slot />
  </section>
</template>

<style scoped>
.ui-group {
  padding: var(--space-3) var(--space-0);
  color: var(--color-text);
  font: var(--font-regular) var(--text-md) / var(--line-md) var(--font-sans);
  overflow-wrap: anywhere;
}
.ui-group + .ui-group {
  border-top: 1px solid var(--color-border);
}
.ui-group h3 {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin: var(--space-0) var(--space-0) var(--space-2);
  font: var(--font-semibold) var(--text-lg) / var(--line-lg) var(--font-sans);
}
.ui-group h3 :deep(svg) {
  margin: var(--space-0);
  width: var(--space-3);
  height: var(--space-3);
  color: var(--color-text-secondary);
}
.ui-group dl {
  margin: var(--space-0);
  display: grid;
  grid-template-columns: min(8em, 32%) minmax(0, 1fr);
  gap: var(--space-2) var(--space-3);
}
.ui-group dt {
  color: var(--color-text-tertiary);
}
.ui-group dd {
  margin: var(--space-0);
  text-align: left;
  white-space: pre-wrap;
  font-variant-numeric: tabular-nums;
}
.ui-mono {
  font-family: var(--font-mono);
}
.ui-number {
  font-weight: var(--font-semibold);
}
</style>
