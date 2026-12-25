<script setup>
import { ref, watch } from 'vue'
import { Sparkles } from 'lucide-vue-next'
import UiStatusTag from './ui/UiStatusTag.vue'
import { api } from './api'
import { dict } from '../src/shared'
const props = defineProps({ userId: [Number, String], embedded: Boolean })
const intents = {
  HIGH: { tone: 'success', label: '高意向' },
  MEDIUM: { tone: 'warning', label: '中意向' },
  LOW: { tone: 'neutral', label: '低意向' },
}
const data = ref(),
  hint = ref('')
watch(
  () => props.userId,
  async (id) => {
    data.value = null
    hint.value = '正在加载…'
    try {
      const result = id ? await api('/ai/admin/profile/' + id) : null
      if (props.userId !== id) return
      data.value = result
      hint.value = '暂无画像，租客使用 AI 找房后自动生成。'
    } catch (e) {
      if (props.userId === id) hint.value = e.message
    }
  },
  { immediate: true },
)
</script>
<template>
  <div class="ui-profile" :class="{ 'ui-embedded': embedded }">
    <div v-if="!embedded || data" class="ui-profile-head">
      <div v-if="!embedded" class="ui-profile-title"><Sparkles aria-hidden="true" />AI 客户画像</div>
      <span v-else>客户意向</span>
      <UiStatusTag v-if="data" :tone="intents[data.intentLevel]?.tone ?? 'neutral'" dot>
        {{ intents[data.intentLevel]?.label ?? '待判断' }}
      </UiStatusTag>
    </div>
    <template v-if="data">
      <div class="ui-attributes">
        <div>
          <small>月租预算</small>{{ data.budgetMin ?? '不限' }} ~ {{ data.budgetMax ?? '不限' }} 元
        </div>
        <div><small>意向区域</small>{{ data.preferredRegions || '不限' }}</div>
        <div><small>户型偏好</small>{{ dict.roomNum[data.preferredRoomNum] || '不限' }}</div>
        <div><small>租住方式</small>{{ dict.rentType[data.rentType] || '不限' }}</div>
      </div>
      <div class="ui-features" v-if="data.featureTags">
        <span v-for="tag in data.featureTags.split(/[,，]/).filter(Boolean)" :key="tag">#{{ tag }}</span>
      </div>
      <div class="ui-advice"><strong>AI 跟进建议</strong>{{ data.aiSummary || '尚无跟进建议' }}</div>
    </template>
    <span v-else>{{ hint }}</span>
  </div>
</template>

<style scoped>
.ui-profile {
  display: grid;
  gap: var(--space-3);
  overflow-wrap: anywhere;
  padding: var(--space-3);
  background: var(--color-surface-muted);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  font: var(--font-regular) var(--text-md) / var(--line-md) var(--font-sans);
  color: var(--color-text-secondary);
}
.ui-embedded {
  border: none;
  padding-top: var(--space-0);
}
.ui-profile-head,
.ui-profile-title,
.ui-features {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}
.ui-profile-head {
  justify-content: space-between;
}
.ui-profile-title,
.ui-attributes div,
.ui-advice strong {
  font-weight: var(--font-semibold);
  color: var(--color-text);
}
.ui-profile-title svg {
  margin: var(--space-0);
  width: var(--space-3);
  height: var(--space-3);
  color: var(--color-text-secondary);
}
.ui-attributes {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-2);
}
.ui-attributes div,
.ui-features span,
.ui-advice {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
}
.ui-attributes div {
  padding: var(--space-2) var(--space-3);
}
.ui-attributes small,
.ui-features span,
.ui-advice strong {
  font-size: var(--text-sm);
  line-height: var(--line-sm);
}
.ui-attributes small,
.ui-advice strong {
  display: block;
  margin-bottom: var(--space-1);
}
.ui-attributes small {
  font-weight: var(--font-regular);
  color: var(--color-text-secondary);
}
.ui-features {
  flex-wrap: wrap;
}
.ui-features span {
  padding: var(--space-1) var(--space-2);
}
.ui-advice {
  padding: var(--space-3);
}
</style>
