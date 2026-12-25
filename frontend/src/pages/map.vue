<script setup>
import { computed, ref } from 'vue';
import { onLoad, onShow } from '@dcloudio/uni-app';
import { list, likes, like, more, loading, error, search, summary, favorites, loadMore, retry } from '../houseFeed';
import HomeCard from '../components/HomeCard.vue';

const selected = ref(0);
const mapped = computed(() => list.value.filter((h) =>
  Number(h.latitude) && Math.abs(h.latitude) <= 90 &&
  Number(h.longitude) && Math.abs(h.longitude) <= 180,
));
const current = computed(() => mapped.value[selected.value]);
const markers = computed(() =>
  mapped.value.map((h, i) => ({
    id: i + 1,
    latitude: Number(h.latitude),
    longitude: Number(h.longitude),
    iconPath: '/static/0s.png',
    width: 32,
    height: 32,
    zIndex: i === selected.value ? 10 : 1,
    callout: {
      content: '¥' + h.price,
      display: 'ALWAYS',
      color: '#ffffff',
      bgColor: i === selected.value ? '#ce5426' : '#007762',
      padding: 6,
      fontSize: 13,
      borderRadius: 8,
    },
  })),
);
function selectMarker(e) {
  const index = Number(e.detail?.markerId ?? e.markerId) - 1;
  if (mapped.value[index]) selected.value = index;
}
function back() {
  if (getCurrentPages().length > 1) uni.navigateBack();
  else uni.switchTab({ url: '/pages/home' });
}
function step(delta) {
  const n = mapped.value.length;
  selected.value = (selected.value + n + delta) % n;
}
onLoad(() => {
  if (!summary.value) search({}, '全国');
});
onShow(() => favorites().catch(() => (likes.value = [])));
</script>
<template>
  <view class="map-page">
    <view class="line matches">
      <text class="fill cut">{{ summary }}</text>
      <text v-if="loading">加载中…</text>
      <text v-else-if="error" class="link tap-target" @tap="retry">重新加载</text>
      <text v-else-if="more" class="link tap-target" @tap="loadMore">加载更多</text>
      <text v-else>地图上 {{ mapped.length }} 套</text>
    </view>
    <template v-if="current">
      <map class="canvas" :latitude="markers[selected].latitude" :longitude="markers[selected].longitude"
        :scale="12" :markers="markers" @markertap="selectMarker" @callouttap="selectMarker" />
      <view class="dock">
        <view v-if="mapped.length > 1" class="line pager">
          <button class="pager-button" @tap="step(-1)">‹ 上一套</button>
          <text>{{ selected + 1 }} / {{ mapped.length }}</text>
          <button class="pager-button" @tap="step(1)">下一套 ›</button>
        </view>
        <HomeCard :key="current.id" :item="current" show-like
          :liked="likes.includes(String(current.id))" @like="like(current.id)" />
      </view>
    </template>
    <view v-else-if="!loading" class="empty">
      <view class="name">{{ error || (list.length ? '当前房源暂无坐标' : '暂无匹配房源') }}</view>
      <view v-if="!error && !list.length" class="sub">试试更换城市或放宽筛选条件</view>
      <button class="primary" size="mini" @tap="back">返回列表调整筛选</button>
    </view>
  </view>
</template>
<style scoped>
.map-page {
  display: flex;
  flex-direction: column;
  height: calc(100vh - var(--window-top, 0px));
  background: var(--color-surface);
}
.canvas {
  flex: 1;
  width: 100%;
  min-height: 0;
}
.matches {
  padding: 16rpx 28rpx;
  font-size: var(--text-sm);
  color: var(--color-text-secondary);
}
.matches .fill {
  color: var(--color-primary-hover);
  font-weight: 600;
  font-size: 26rpx;
}
.dock {
  padding: 16rpx 24rpx calc(6rpx + env(safe-area-inset-bottom, 0px));
}
.pager {
  margin-bottom: 12rpx;
  color: var(--color-text-secondary);
  font-size: 26rpx;
}
.pager-button {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 32px;
  padding: 6rpx 18rpx;
  font-size: 26rpx;
  background: var(--color-primary-subtle);
  color: var(--color-primary-hover);
  border-radius: 36rpx;
}
</style>
