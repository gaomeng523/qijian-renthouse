<script setup>
import { ref, nextTick, onMounted } from 'vue';
import { onShow } from '@dcloudio/uni-app';
import AccountList from '../components/AccountList.vue';
import { go } from '../api';
const panel = ref();
onMounted(() => panel.value.load());
onShow(() => panel.value?.load());
</script>
<template>
  <view class="advisory row" style="margin: 28rpx 32rpx 0" @tap="go('ai')">
    <view class="portrait"
      ><image class="advisor-icon" src="/static/advisor.svg" /><view class="online"
    /></view>
    <view class="fill"
      ><view class="row"
        ><view class="name">栖间 AI 租住顾问</view><text class="official">官方</text></view
      >
      <view class="sub">找房对比、预约看房、合同排雷</view> </view
    ><text class="advisor-arrow">›</text>
  </view>
  <AccountList ref="panel" kind="inbox" />
</template>
<style scoped>
.portrait {
  position: relative;
  line-height: 0;
}
.online {
  position: absolute;
  bottom: 2rpx;
  right: 0;
  width: 23rpx;
  height: 23rpx;
  border: 4rpx solid white;
  border-radius: 100%;
  background: #20be7e;
}
.official {
  background: #008572;
  color: white;
  border-radius: 10rpx;
  font-size: 20rpx;
  padding: 2rpx 10rpx;
}
</style>
