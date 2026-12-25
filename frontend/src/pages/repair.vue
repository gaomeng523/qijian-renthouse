<script setup>
import { ref } from 'vue';
import { onLoad } from '@dcloudio/uni-app';
import { api, me, task } from '../api';
import { repairTypes } from '../shared';

const title = ref('');
const content = ref('');
const kind = ref('REPAIR');
const hints = {
  REPAIR: '请描述故障位置、具体问题和方便上门的时间',
  COMPLAINT: '请说明发生时间、地点、具体情况和诉求',
  SUGGEST: '请描述希望改善的地方和你的建议',
};
let ids = {};
onLoad((o) => {
  ids = { orderId: o.id, houseId: o.house };
});
const { run: submit, busy } = task(async () => {
  if (!title.value.trim() || !content.value.trim()) throw Error('请填写标题和描述');
  await api('/order/repair/submit', {
    ...ids,
    userId: me().userId,
    userName: me().nickName,
    title: title.value.trim(),
    content: content.value.trim(),
    type: kind.value,
  });
  uni.navigateBack({ success: () => uni.showToast({ title: '工单已提交', icon: 'success' }) });
});
</script>
<template>
  <view class="wrap form">
    <view class="card">
      <view class="label">工单类型</view>
      <view class="row types">
        <button v-for="(label, key) in repairTypes" :key="key" :disabled="busy"
          class="choice" :class="{ selected: kind === key }" @tap="kind = key">{{ label }}</button>
      </view>
      <view class="line">
        <text class="label">工单标题</text>
        <text class="counter">{{ title.length }}/80</text>
      </view>
      <input class="subject" placeholder="请输入工单标题" v-model="title" maxlength="80"
        :disabled="busy" :cursor-spacing="20" />
      <view class="line">
        <text class="label">详细描述</text>
        <text class="counter">{{ content.length }}/500</text>
      </view>
      <textarea class="details" v-model="content" :placeholder="hints[kind]" maxlength="500"
        :disabled="busy" :cursor-spacing="28" />
    </view>
    <button class="primary big submit" :disabled="busy" @tap="submit()">
      {{ busy ? '提交中…' : '提交工单' }}
    </button>
  </view>
</template>
<style scoped>
.form {
  padding-bottom: calc(48rpx + env(safe-area-inset-bottom, 0px));
}
.label {
  font-size: 30rpx;
  font-weight: 600;
}
.types {
  margin: 20rpx 0 36rpx;
}
.choice {
  flex: 1;
  font-size: 28rpx;
  border-radius: 42rpx;
  background: #f4f7f6;
  color: var(--color-text-secondary);
}
.selected {
  background: var(--color-primary-subtle);
  color: var(--color-primary-hover);
  box-shadow: inset 0 0 0 1px var(--color-primary);
  font-weight: 600;
}
.subject, .details {
  display: block;
  width: 100%;
  background: #f4f7f6;
  font-size: 28rpx;
  margin-top: 16rpx;
  padding: 22rpx;
  border-radius: 18rpx;
}
.subject {
  height: 90rpx;
  margin-bottom: 32rpx;
  padding: 0 22rpx;
}
.details {
  height: 304rpx;
  line-height: 1.6;
}
.counter {
  color: var(--color-text-tertiary);
  font-size: 26rpx;
}
.submit {
  margin-top: 36rpx;
  border-radius: 48rpx;
}
</style>
