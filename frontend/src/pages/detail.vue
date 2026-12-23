<script setup>
import { ref } from 'vue';
import { onLoad, onShow } from '@dcloudio/uni-app';
import { api, go, me, auth, task, photo, toast } from '../api';
import { display } from '../shared';
const h = ref(),
  liked = ref(false),
  images = ref([]);
let id;
onLoad((o) => (id = o.id));
const { run: load, error } = task(async () => {
  h.value = display(await api('/house/nologin/detail?id=' + id));
  images.value = [
    ...new Set([h.value.coverImage, ...(h.value.images || [])].filter(Boolean).map(photo)),
  ];
  if (!images.value.length) images.value = ['/static/room.jpg'];
  const userId = me().userId;
  if (userId) {
    api('/order/history/record', { userId, houseId: id }).catch(() => {});
    liked.value = await api('/order/favorite/check?userId=' + userId + '&houseId=' + id);
  }
});
onShow(() => load());
const { run: like } = task(async () => {
  if (auth())
    liked.value = await api('/order/favorite/toggle', { userId: me().userId, houseId: id });
});
const { run: chat } = task(async () => {
  if (!auth()) return;
  const a = h.value;
  if (!a.landlordId) return toast('此房源暂未分配接待人');
  const session = await api('/chat/session/create', {
    userId: me().userId,
    userName: me().nickName,
    targetId: a.landlordId,
    targetName: a.landlordName,
    houseId: id,
    houseTitle: a.title,
  });
  go('chat?id=' + session.id);
});
function location() {
  const a = h.value;
  uni.openLocation({
    latitude: Number(a.latitude),
    longitude: Number(a.longitude),
    name: a.communityName || a.title,
    address: a.address,
    fail: () => toast('当前环境无法打开地图'),
  });
}
</script>
<template>
  <view class="paper" v-if="h && h.id" style="padding-bottom: 180rpx">
    <swiper indicator-dots circular style="height: 510rpx"
      ><swiper-item v-for="(src, i) in images" :key="i"
        ><image
          mode="aspectFill"
          style="width: 100%; height: 100%"
          :src="src"
          @error="images[i] = '/static/room.jpg'" /></swiper-item
    ></swiper>
    <view class="wrap"
      ><view v-if="images.includes('/static/room.jpg')" class="sub"
        >相册含示意图，请以实地看房为准。</view
      ><view class="line"
        ><view class="title fill">{{ h.title }}</view
        ><text style="font-size: 50rpx; color: #df654f" @tap="like()">{{
          liked ? '♥' : '♡'
        }}</text></view
      ><view class="price">¥{{ h.price }}<text> /月</text></view>
      <view class="chips"
        ><text class="tag">{{ h.rentTypeName }}</text
        ><text class="tag" v-for="t in h.tagNames" :key="t">{{ t }}</text></view
      >
      <view class="line stats"
        ><view>{{ h.roomNumName }}<view class="sub">户型</view></view
        ><view>{{ h.area || '—' }}㎡<view class="sub">面积</view></view
        ><view>{{ h.positionName }}<view class="sub">朝向</view></view
        ><view
          >{{ h.floor || '—' }}/{{ h.totalFloor || '—' }}<view class="sub">楼层</view></view
        ></view
      >
      <view class="advisory row" @tap="go('ai?contextHouseId=' + h.id)"
        ><image class="advisor-icon" src="/static/advisor.svg" /><view class="fill"
          ><view class="name">✦ 问问 AI 这套房</view
          ><view class="sub">了解租金与配套，帮你预约看房</view></view
        ><text class="advisor-arrow">›</text></view
      >
      <view class="title">位置</view>{{ h.cityName }} {{ h.regionName }} {{ h.address }}
      <text v-if="h.latitude && h.longitude" class="link" @tap="location">查看地图</text>
      <view class="title">房源介绍</view
      ><view class="break">{{ h.description || '暂无介绍' }}</view>
      <view class="chips"
        ><text v-for="d in h.deviceNames" :key="d" class="chip">{{ d }}</text></view
      >
      <view v-if="h.status === 'UP'" class="link" @tap="auth() && go('lease?id=' + h.id)"
        >查看租赁费用并申请租赁 ›</view
      > </view
    ><view class="bottom row"
      ><button class="soft" @tap="chat()">在线咨询</button
      ><button class="primary" :disabled="h.status !== 'UP'" @tap="auth() && go('book?id=' + h.id)">
        {{ h.status === 'UP' ? '预约看房' : '暂不可约' }}
      </button></view
    ></view
  >
  <view class="empty" v-else @tap="load()">{{ error || '加载中…' }}</view>
</template>
<style scoped>
.bottom .primary {
  flex: 1.55;
  box-shadow: 0 8rpx 20rpx #00857226;
}
.bottom .soft {
  border: 1px solid #bde5d9;
}
.stats {
  border-block: 1px solid #eee;
  padding: 30rpx 0;
  margin: 24rpx 0;
  text-align: center;
  font-weight: 600;
}
.stats .sub {
  font-weight: 400;
}
</style>
