<script setup>
import { computed } from 'vue';

const model = defineModel({ required: true });
const emit = defineEmits(['activate']);
const props = defineProps({
  panelId: String,
  disabled: Boolean,
  items: { type: Array, required: true },
});
const selected = computed(() => props.items.findIndex((item) => item.value === model.value));

function activate(value) {
  if (props.disabled) return;
  model.value = value;
  // Re-selecting the current tab also refreshes the list.
  emit('activate', value);
}

function navigate(event, index) {
  if (props.disabled) return;
  const count = props.items.length;
  const target = {
    ArrowLeft: (index + count - 1) % count,
    ArrowRight: (index + 1) % count,
    Home: 0,
    End: count - 1,
  }[event.key];
  if (typeof target !== 'number') return;
  event.preventDefault();
  activate(props.items[target].value);
  event.currentTarget.parentElement.children[target].focus();
}
</script>

<template>
  <div class="ui-tabs" :role="panelId ? 'tablist' : 'group'">
    <button
      v-for="(item, i) in items"
      :key="item.value"
      type="button"
      :aria-disabled="disabled || undefined"
      :id="panelId ? panelId + '-tab-' + item.value : undefined"
      :role="panelId ? 'tab' : undefined"
      :aria-controls="panelId"
      :aria-selected="panelId ? selected === i : undefined"
      :aria-pressed="panelId ? undefined : selected === i"
      :tabindex="!panelId || i === Math.max(0, selected) ? 0 : -1"
      @click="activate(item.value)"
      @keydown="navigate($event, i)"
    >
      {{ item.label }}<span v-if="item.count != null">{{ item.count }}</span>
    </button>
  </div>
</template>

<style scoped>
.ui-tabs {
  display: flex;
  gap: var(--space-4);
  border-bottom: 1px solid var(--color-border);
}
.ui-tabs button,
.ui-tabs button:not(:disabled):hover {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
  padding: var(--space-2) var(--space-0);
  border: 0;
  border-bottom: 2px solid transparent;
  border-radius: 0;
  color: var(--color-text-secondary);
  background: transparent;
  font: var(--font-medium) var(--text-md) / var(--line-md) var(--font-sans);
  transition: none;
}
.ui-tabs button:not(:disabled):hover {
  color: var(--color-text);
}
.ui-tabs button:is([aria-selected='true'], [aria-pressed='true']),
.ui-tabs button:is([aria-selected='true'], [aria-pressed='true']):hover {
  color: var(--color-primary);
  border-bottom-color: currentColor;
}
.ui-tabs span {
  font-size: var(--text-sm);
}
.ui-tabs button:focus-visible {
  outline: none;
  box-shadow: var(--focus-ring);
}
</style>
