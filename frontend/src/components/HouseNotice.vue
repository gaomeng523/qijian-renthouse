<script setup>
import { tab } from '../api';

defineProps({ message: String, houseId: [Number, String] });
defineEmits(['retry']);
function detail(id) {
  uni.redirectTo({ url: '/pages/detail?id=' + id });
}
</script>
<template>
  <view class="wrap">
    <view class="card notice">
      <view class="name break">{{ message }}</view>
      <view class="row actions">
        <button v-if="houseId" @tap="detail(houseId)">查看房源详情</button>
        <button v-else @tap="$emit('retry')">重试</button>
        <button class="primary" @tap="tab('home')">返回找房</button>
      </view>
    </view>
  </view>
</template>
<style scoped>
.notice {
  text-align: center;
  padding: var(--space-5) var(--space-3);
  color: var(--color-text);
}
.actions {
  margin-top: var(--space-4);
}
.actions button {
  min-height: 40px;
  flex: 1;
  padding-inline: var(--space-1);
  border-radius: var(--radius-lg);
}
</style>
