<script setup>
import { computed, ref, watch } from 'vue';
import { formatTime, repairStatuses, repairTypes } from '../shared';
import { go } from '../api';

const props = defineProps({
  rows: { type: Array, required: true },
  busy: Boolean,
  error: String,
});
defineEmits(['retry']);
const filters = { all: '全部', ...repairStatuses };
const status = ref('all');
const visible = computed(() => status.value === 'all'
  ? props.rows
  : props.rows.filter((row) => row.status === status.value));

// 从提交页返回后，避免新工单被原筛选条件隐藏。
watch(() => props.rows.length, (count, previous) => {
  if (count > previous && status.value !== 'PENDING') status.value = 'all';
});
</script>
<template>
  <view class="tickets">
    <view class="line heading">
      <text class="summary">共 {{ visible.length }} 个工单</text>
      <button class="primary submit" @tap="go('repair')">提交工单</button>
    </view>
    <view class="row filters">
      <button v-for="(label, key) in filters" :key="key" class="filter"
        :class="{ selected: status === key }" @tap="status = key">{{ label }}</button>
    </view>
    <view v-if="error" class="empty" @tap="$emit('retry')">{{ error }}，点击重试</view>
    <view v-else-if="busy && !rows.length" class="empty">加载中…</view>
    <view v-else-if="!visible.length" class="card empty">
      <view class="name">{{ status === 'all' ? '暂无工单' : '暂无' + filters[status] + '的工单' }}</view>
      <view v-if="!rows.length" class="sub">需要报修或反馈问题？点击上方「提交工单」</view>
      <button v-else size="mini" class="soft see-all" @tap="status = 'all'">查看全部工单</button>
    </view>
    <view v-for="r in visible" :key="r.id" class="card ticket">
      <view class="line">
        <text class="name fill break">{{ r.title }}</text>
        <text class="badge" :class="r.status">{{ repairStatuses[r.status] || r.status }}</text>
      </view>
      <view class="row meta">
        <text class="type">{{ repairTypes[r.type] || r.type }}</text>
        <text>{{ formatTime(r.createTime) }} 提交</text>
      </view>
      <view class="break description">{{ r.content }}</view>
      <view v-if="r.handleRemark" class="reply">
        <view class="caption">管家处理意见</view>
        <view class="break description">{{ r.handleRemark }}</view>
      </view>
    </view>
  </view>
</template>
<style scoped>
.tickets {
  padding-bottom: env(safe-area-inset-bottom, 0px);
}
.summary {
  color: var(--color-text-secondary);
  font-size: 26rpx;
}
.submit {
  border-radius: 48rpx;
  padding: 16rpx 36rpx;
}
.filters {
  gap: 10rpx;
  margin: 26rpx 0;
}
.filter {
  flex: 1;
  white-space: nowrap;
  padding: 0;
  line-height: 76rpx;
  background: white;
  color: var(--color-text-secondary);
  font-size: 26rpx;
  border-radius: 40rpx;
}
.selected {
  color: white;
  font-weight: 600;
  background: var(--g);
}
.ticket .badge {
  flex: none;
  padding: 6rpx 18rpx;
}
.ticket .PENDING {
  background: var(--color-warning-bg);
  color: var(--color-warning-fg);
}
.ticket .PROCESSING {
  background: var(--color-info-bg);
  color: var(--color-info-fg);
}
.ticket .REJECTED {
  background: var(--color-danger-bg);
  color: var(--color-danger-fg);
}
.meta {
  font-size: 24rpx;
  margin: 14rpx 0 22rpx;
  color: var(--color-text-tertiary);
}
.type {
  font-weight: 600;
  color: var(--color-text-secondary);
  padding-right: 16rpx;
  border-right: 1px solid var(--color-border);
}
.description {
  white-space: pre-wrap;
  color: #374f4b;
}
.reply {
  margin-top: 24rpx;
  background: #f1f8f5;
  padding: 20rpx 22rpx;
  border-radius: 16rpx;
  font-size: 26rpx;
}
.caption {
  color: var(--color-primary-hover);
  font-size: 24rpx;
  font-weight: 600;
  margin-bottom: 8rpx;
}
.see-all {
  margin-top: 24rpx;
}
</style>
