<script setup>
import { ref } from 'vue';
import { dict } from '../shared';
import { toast } from '../api';

const props = defineProps({ filters: { type: Object, required: true } });
const emit = defineEmits(['close', 'apply']);
const draft = ref({ ...props.filters });

function reset() {
  draft.value = { room: '', max: '', subway: false };
}
function apply() {
  const { max } = draft.value;
  if (max !== '' && (!Number.isInteger(Number(max)) || Number(max) <= 0))
    return toast('请输入大于 0 的月租金额');
  emit('apply', { ...draft.value });
}
</script>
<template>
  <view class="overlay">
    <view class="mask" @tap="$emit('close')" @touchmove.stop.prevent />
    <view class="sheet">
      <view class="line heading">
        <text>筛选房源</text>
        <button class="close" aria-label="关闭筛选" @tap="$emit('close')">×</button>
      </view>
      <scroll-view scroll-y class="options">
        <view class="content">
          <view class="name">居室</view>
          <view class="chips">
            <text
              v-for="(v, k) in dict.roomNum"
              :key="k"
              class="chip tap-target"
              :class="{ active: draft.room === k }"
              @tap="draft.room = draft.room === k ? '' : k"
              >{{ v }}</text>
          </view>
          <view class="line budget">
            <text class="name">最高月租</text>
            <view class="row amount">
              <input class="price-input" v-model="draft.max" type="number" maxlength="7" placeholder="不限" confirm-type="done" />
              <text>元/月</text>
            </view>
          </view>
          <view class="line transit" @tap="draft.subway = !draft.subway">
            <text class="name">近地铁</text>
            <view class="toggle" :class="{ enabled: draft.subway }"><view class="knob" /></view>
          </view>
        </view>
      </scroll-view>
      <view class="row actions">
        <button class="action reset" @tap="reset">重置</button>
        <button class="action primary" @tap="apply">确定</button>
      </view>
    </view>
  </view>
</template>
<style scoped>
.overlay, .mask {
  position: fixed;
  inset: 0;
  z-index: 100;
}
.overlay {
  /* 微信可用视口已扣除原生标签栏，H5 需额外避开固定的标签栏。 */
  bottom: var(--window-bottom, 0px);
  display: flex;
  align-items: flex-end;
}
.mask {
  position: absolute;
  background: rgba(13, 34, 31, .45);
}
.sheet {
  position: relative;
  z-index: 101;
  width: 100%;
  display: flex;
  flex-direction: column;
  max-height: 88%;
  border-radius: 40rpx 40rpx 0 0;
  background: var(--color-surface);
}
.heading, .actions {
  flex: none;
  padding: 24rpx 32rpx;
}
.heading {
  padding-bottom: 10rpx;
  font-weight: bold;
  font-size: 38rpx;
}
.close {
  display: flex;
  align-items: center;
  justify-content: center;
  min-width: 34px;
  min-height: 34px;
  width: 72rpx;
  height: 72rpx;
  line-height: 68rpx;
  padding: 0;
  font-size: 44rpx;
  border-radius: 50%;
  color: var(--color-text-secondary);
  background: var(--gray-50);
}
.options {
  min-height: 0;
  flex: 0 1 auto;
  height: 430rpx;
}
.content {
  padding: 12rpx 32rpx;
}
.chips {
  margin: 20rpx 0 26rpx;
}
.chip {
  flex: 1;
  text-align: center;
  white-space: nowrap;
  font-size: 26rpx;
  padding: 16rpx 12rpx;
  border-radius: 14rpx;
}
.chip.active {
  font-weight: 600;
  background: var(--color-primary-subtle);
  box-shadow: inset 0 0 0 1px var(--color-primary);
}
.budget, .transit {
  border-top: 1px solid var(--color-border);
  min-height: 122rpx;
}
.amount {
  border-radius: 16rpx;
  background: var(--gray-50);
  padding: 12rpx 20rpx;
  color: var(--color-text-secondary);
  font-size: 26rpx;
}
.price-input {
  text-align: right;
  width: 166rpx;
  color: var(--color-text);
  font-size: 30rpx;
}
.toggle {
  border-radius: 50rpx;
  width: 88rpx;
  padding: 5rpx;
  background: var(--gray-300);
}
.knob {
  background: white;
  width: 40rpx;
  height: 40rpx;
  border-radius: 50%;
}
.enabled {
  background: var(--g);
}
.enabled .knob {
  margin-left: auto;
}
.actions {
  border-top: 1px solid var(--color-border);
  padding-bottom: calc(var(--space-3) + env(safe-area-inset-bottom, 0px));
}
.action {
  border-radius: 50rpx;
  padding: 0;
  line-height: 88rpx;
  font-size: 32rpx;
}
.reset {
  flex: 1;
}
.primary {
  flex: 2;
}
</style>
