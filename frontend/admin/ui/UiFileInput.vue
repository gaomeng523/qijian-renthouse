<script setup>
import { ref } from 'vue';
import { Upload } from 'lucide-vue-next';
import UiButton from './UiButton.vue';

defineOptions({ inheritAttrs: false });
defineProps({ disabled: Boolean, hint: { type: String, default: '未选择文件' } });
const emit = defineEmits(['change']);
const input = ref(null);
const filename = ref('');
function choose(event) {
  const file = event.target.files[0];
  if (!file) return;
  filename.value = file.name;
  emit('change', file);
}
</script>

<template>
  <span class="ui-file">
    <input v-bind="$attrs" ref="input" type="file" hidden :disabled="disabled" @change="choose" />
    <UiButton variant="secondary" :disabled="disabled" @click="input.click()">
      <template #icon><Upload /></template>选择文件
    </UiButton>
    <span aria-live="polite">{{ filename || hint }}</span>
  </span>
</template>

<style scoped>
.ui-file {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--space-2);
  font: var(--font-regular) var(--text-md) / var(--line-md) var(--font-sans);
  color: var(--color-text-tertiary);
  overflow-wrap: anywhere;
}
</style>
