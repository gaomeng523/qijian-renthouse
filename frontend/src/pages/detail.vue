<script setup>
import { ref } from 'vue';
import { onLoad, onShow } from '@dcloudio/uni-app';
import { api, go, me, auth, task, photo, toast } from '../api';
import { depositOf, display } from '../shared';
import HouseNotice from '../components/HouseNotice.vue';
const h = ref(),
  liked = ref(false),
  images = ref([]);
let id;
onLoad((o) => (id = o.id));
const { run: load, error } = task(async () => {
  h.value = null;
  liked.value = false;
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
  <view class="paper detail" v-if="h && h.id">
    <swiper indicator-dots circular style="height: 510rpx"
      ><swiper-item v-for="(src, i) in images" :key="i"
        ><image
          mode="aspectFill"
          style="width: 100%; height: 100%"
          :src="src"
          @error="images[i] = '/static/room.jpg'" /></swiper-item
    ></swiper>
    <view class="wrap detail-content"
      ><view v-if="images.includes('/static/room.jpg')" class="sub"
        >相册含示意图，请以实地看房为准。</view
      ><view class="line"
        ><view class="title fill">{{ h.title }}</view
        ><button class="favorite-btn" :class="{ liked }" :aria-label="liked ? '取消收藏' : '收藏房源'" @tap="like()">
          {{ liked ? '♥' : '♡' }}
        </button></view
      ><view class="row pricing">
        <view class="price">¥{{ h.price }}<text> /月</text></view>
        <text v-if="depositOf(h) != null" class="deposit">押金 ¥{{ depositOf(h) }}</text>
      </view>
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
      <view class="title">位置</view>
      <view class="line">
        <text class="fill break">{{ h.cityName }} {{ h.regionName }} {{ h.address }}</text>
        <text v-if="h.latitude && h.longitude" class="link tap-target" @tap="location">查看地图</text>
      </view>
      <view class="title">房源介绍</view
      ><view class="break">{{ h.description || '暂无介绍' }}</view>
      <view v-if="h.deviceNames.length" class="chips devices">
        <text v-for="d in h.deviceNames" :key="d" class="chip">{{ d }}</text>
      </view>
    </view>
    <view class="detail-actions row">
      <button class="consult" @tap="chat()">
        <image class="consult-icon" src="/static/3s.png" mode="aspectFit" />
        <text>在线咨询</text>
      </button>
      <button v-if="h.status === 'UP'" class="lease" @tap="auth() && go('lease?id=' + h.id)">
        <text>申请租赁</text>
      </button>
      <button class="book" :disabled="h.status !== 'UP'" @tap="auth() && go('book?id=' + h.id)">
        <text>{{ h.status === 'UP' ? '预约看房' : '暂不可约' }}</text>
      </button>
    </view>
  </view>
  <HouseNotice v-else-if="error" :message="error" @retry="load()" />
  <view v-else class="empty">加载中…</view>
</template>
<style scoped>
.detail {
  --action-height: max(40px, 88rpx);
  --bar-padding: var(--space-2);
  --safe-bottom: env(safe-area-inset-bottom, 0px);
  padding-bottom: calc(
    var(--action-height) + 2 * var(--bar-padding) + var(--safe-bottom) + var(--space-3)
  );
}
.detail-content {
  padding: var(--space-2) var(--space-4) 0;
}
.detail-content .title {
  margin: var(--space-3) 0 var(--space-2);
}
.pricing {
  align-items: baseline;
  gap: var(--space-3);
  font-variant-numeric: tabular-nums;
}
.deposit {
  font-size: var(--text-sm);
  color: var(--color-text-secondary);
}
.devices {
  margin-bottom: 0;
}
.detail-actions {
  position: fixed;
  z-index: 3;
  left: 0;
  right: 0;
  bottom: 0;
  padding: var(--bar-padding) var(--space-3) calc(var(--bar-padding) + var(--safe-bottom));
  background: var(--color-surface);
  box-shadow: 0 -1px var(--color-border);
}
.detail-actions button {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 1;
  height: var(--action-height);
  padding: 0;
  border-radius: var(--radius-lg);
  font-size: var(--text-lg);
  font-weight: 600;
  line-height: 1.25;
  white-space: nowrap;
}
.detail-actions button text {
  white-space: nowrap;
}
.detail-actions button::after {
  display: none;
}
.detail-actions .consult {
  flex: none;
  flex-direction: column;
  gap: 4rpx;
  width: 124rpx;
  background: transparent;
  color: var(--color-text-secondary);
  font-size: var(--text-sm);
  font-weight: 400;
}
.consult-icon {
  width: 40rpx;
  height: 40rpx;
}
.lease {
  border: 1px solid var(--color-primary);
  color: var(--color-primary);
  background: var(--color-surface);
}
.book {
  color: var(--color-on-primary);
  background: var(--color-primary);
}
.book[disabled] {
  color: var(--color-text-tertiary);
  background: var(--gray-100);
}
.stats {
  border-block: 1px solid #eee;
  padding: var(--space-3) 0;
  margin: var(--space-3) 0;
  text-align: center;
  font-weight: 600;
}
.stats .sub {
  font-weight: 400;
}
.favorite-btn {
  flex: none;
  width: 44px;
  height: 44px;
  padding: 0;
  line-height: 44px;
  font-size: 50rpx;
  color: var(--gray-500);
  background: var(--color-surface-muted);
  border-radius: 50%;
}
.favorite-btn.liked {
  color: var(--color-danger-fg);
  background: var(--color-danger-bg);
}
</style>
