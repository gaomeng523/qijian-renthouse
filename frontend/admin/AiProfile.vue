<script setup>
import { ref, watch } from 'vue'
import { Sparkles } from 'lucide-vue-next'
import { api } from './api'
import { dict } from '../src/shared'
const props = defineProps({ userId: [Number, String] })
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
  <div class="profile">
    <div class="line">
      <b><Sparkles />AI 客户画像</b
      ><em v-if="data" :class="data.intentLevel">{{
        { HIGH: '高意向', MEDIUM: '中意向', LOW: '低意向' }[data.intentLevel] || '待判断'
      }}</em>
    </div>
    <template v-if="data">
      <div class="attributes">
        <div>
          <small>月租预算</small>{{ data.budgetMin ?? '不限' }} ~ {{ data.budgetMax ?? '不限' }} 元
        </div>
        <div><small>意向区域</small>{{ data.preferredRegions || '不限' }}</div>
        <div><small>户型偏好</small>{{ dict.roomNum[data.preferredRoomNum] || '不限' }}</div>
        <div><small>租住方式</small>{{ dict.rentType[data.rentType] || '不限' }}</div>
      </div>
      <div class="tags" v-if="data.featureTags">
        <em v-for="t in data.featureTags.split(/[,，]/).filter(Boolean)" :key="t">{{ t }}</em>
      </div>
      <div class="advice"><strong>AI 跟进建议</strong>{{ data.aiSummary || '尚无跟进建议' }}</div>
    </template>
    <small v-else>{{ hint }}</small>
  </div>
</template>
<style scoped>
.profile {
  background: linear-gradient(135deg, #e8f7f1, #f5f7f5);
  padding: 20px;
  border-radius: 16px;
  margin: 22px 0;
  display: grid;
  gap: 10px;
  overflow-wrap: anywhere;
}
b {
  color: var(--g);
  font-size: 16px;
}
.HIGH {
  background: #ffe5d5;
  color: #b8491d;
}
.MEDIUM {
  background: #fff3cd;
  color: #906010;
}
.LOW {
  background: #e2eafa;
  color: #46699b;
}
.attributes {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 9px;
}
.attributes div {
  background: white;
  border: 1px solid #e5eeeb;
  border-radius: 12px;
  padding: 10px 14px;
  font-weight: 600;
}
.attributes small {
  display: block;
  font-size: 12px;
  font-weight: 400;
  margin-bottom: 3px;
}
.tags {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}
.tags em {
  background: white;
  border: 1px solid #c1e7d9;
}
.tags em:before {
  content: '#';
  font-size: 12px;
}
.advice {
  position: relative;
  isolation: isolate;
  overflow: hidden;
  border-radius: 12px;
  padding: 14px 18px;
  background: #d9f2e9;
  color: #155046;
  line-height: 1.8;
}
.advice strong {
  display: block;
  color: #066858;
  margin-bottom: 4px;
}
.advice:before {
  content: '“';
  font: bold 128px Georgia;
  position: absolute;
  top: -24px;
  right: 12px;
  color: #bfebdb;
  z-index: -1;
}
</style>
