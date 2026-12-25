<script setup>
import { ref, computed } from 'vue';
import { onShow, onHide, onReachBottom, onPullDownRefresh, onLoad } from '@dcloudio/uni-app';
import { api, go, photo } from '../api';
import { applyDict, dict } from '../shared';
import { list, likes, loading, error, more, search, loadMore, retry, favorites, like } from '../houseFeed';
import HomeCard from '../components/HomeCard.vue';
import HouseFilters from '../components/HouseFilters.vue';

const cities = ref([{ name: '全国' }]);
const city = ref(0);
const keyword = ref('');
const appliedKeyword = ref('');
const type = ref('');
const sort = ref(0);
const sorts = ['综合排序', '租金升序', '租金降序', '面积优先', '最新发布'];
const types = { all: '全部', whole: '整租', shared: '合租', apartment: '公寓', individual: '个人房源' };
const filters = ref({ room: '', max: '', subway: false });
const show = ref(false);
const failedPhoto = ref(false);
const count = computed(() => Object.values(filters.value).filter(Boolean).length);
const featured = computed(() =>
  !appliedKeyword.value && !type.value && !count.value && !sort.value && list.value.length > 1,
);
const results = computed(() => (featured.value ? list.value.slice(1) : list.value));

function submitSearch() {
  appliedKeyword.value = keyword.value.trim();
  return load();
}
function load() {
  const { room, max, subway } = filters.value;
  const current = cities.value[city.value];
  const params = {
    cityId: current.id,
    keyword: appliedKeyword.value,
    rentType: type.value,
    roomNum: room,
    sortBy: ['', 'price_asc', 'price_desc', 'area_desc', 'newest'][sort.value],
  };
  if (max) params.maxPrice = Number(max);
  if (subway) params.tags = ['subway'];
  const label = [current.name, types[type.value], dict.roomNum[room], max && max + '元以内',
    subway && '近地铁', params.keyword].filter(Boolean).join(' · ');
  failedPhoto.value = false;
  return search(params, label);
}
function openFilters() {
  show.value = true;
}
function closeFilters() {
  show.value = false;
}
function applyFilters(value) {
  filters.value = value;
  closeFilters();
  load();
}
function reset() {
  type.value = '';
  keyword.value = appliedKeyword.value = '';
  sort.value = 0;
  applyFilters({ room: '', max: '', subway: false });
}
onLoad(() => {
  api('/portal/home/nologin/hot_cities')
    .then((d) => cities.value.push(...d))
    .catch(() => {});
  api('/portal/home/nologin/dicts').then(applyDict).catch(() => {});
});
let returningFromMap = false;
function openMap() {
  returningFromMap = true;
  go('map');
}
onShow(() => {
  favorites().catch(() => (likes.value = []));
  if (!returningFromMap) load();
  returningFromMap = false;
});
onHide(closeFilters);
onReachBottom(() => { if (!show.value) loadMore(); });
onPullDownRefresh(async () => {
  if (!show.value) await load();
  uni.stopPullDownRefresh();
});
</script>
<template>
  <page-meta :page-style="show ? 'overflow:hidden' : ''" />
  <view class="wrap paper home">
    <view class="row search">
      <picker :value="city" :range="cities" range-key="name" @change="city = Number($event.detail.value); load()">
        <view class="city cut">{{ cities[city].name }} ▾</view>
      </picker>
      <input class="fill search-input" placeholder="搜小区、区域或特色" confirm-type="search" v-model="keyword" @confirm="submitSearch" />
      <button class="primary search-button" @tap="submitSearch">搜索</button>
    </view>
    <view class="advisory row discover" @tap="go('ai')">
      <view class="row ask-ai">
        <image class="advisor-icon" src="/static/advisor.svg" />
        <text>AI 找房 ›</text>
      </view>
      <text class="shortcut tap-target" @tap.stop="go('ai?quick=rent')">近地铁整租</text>
      <text class="shortcut tap-target" @tap.stop="go('ai?quick=rule')">押金怎么退？</text>
    </view>
    <view v-if="featured" class="hero" @tap="go('detail?id=' + list[0].id)">
      <image class="hero-image" mode="aspectFill" :src="failedPhoto ? '/static/room.jpg' : photo(list[0].coverImage)" @error="failedPhoto = true" />
      <view class="shade">
        <text class="tag">{{ failedPhoto || photo(list[0].coverImage) === '/static/room.jpg' ? '示意图' : '推荐房源' }}</text>
        <view class="title cut">{{ list[0].title }}</view>
        {{ list[0].regionName }}　/　{{ list[0].area }}㎡　/　¥{{ list[0].price }} 每月
      </view>
    </view>
    <view class="line sorting">
      <view class="name">{{ featured ? '为你推荐' : '房源列表' }}</view>
      <view class="row tools">
        <picker :range="sorts" :value="sort" @change="sort = Number($event.detail.value); load()">
          <view class="tap-target">{{ sorts[sort] }} ▾</view>
        </picker>
        <!-- #ifdef MP-WEIXIN -->
        <view class="tap-target map-link" @tap="openMap">地图找房</view>
        <!-- #endif -->
        <view class="tap-target filter-entry" :class="{ applied: count }" @tap="openFilters">
          筛选{{ count ? ' · ' + count : '' }}
        </view>
      </view>
    </view>
    <view class="chips types">
      <text v-for="(v, k) in types" :key="k" class="tap-target chip" :class="{ active: (type || 'all') === k }"
        @tap="type = k === 'all' ? '' : k; load()">{{ v }}</text>
    </view>
    <HomeCard v-for="h in results" :key="h.id" :item="h" show-like
      :liked="likes.includes(String(h.id))" @like="like(h.id)" />
    <view class="empty" v-if="error" @tap="retry">{{ error }}，点击重试</view>
    <view class="empty" v-else-if="loading">加载中…</view>
    <view class="empty" v-else-if="!list.length">
      <view class="name">暂无匹配房源</view>
      <view class="sub">试试更换城市或放宽筛选条件</view>
      <button class="primary" size="mini" @tap="reset">清空筛选</button>
    </view>
    <view class="tap-target sub" v-else-if="more" @tap="loadMore">继续加载</view>
    <HouseFilters v-if="show" :filters="filters" @close="closeFilters" @apply="applyFilters" />
  </view>
</template>
<style scoped>
.home {
  padding-top: 16rpx;
}
.search {
  padding: 8rpx 8rpx 8rpx 24rpx;
  background: white;
  border: 1px solid #cae2d9;
  border-radius: 56rpx;
}
.city {
  min-height: 40px;
  line-height: 40px;
  min-width: 32px;
  max-width: 170rpx;
  padding-right: 18rpx;
  border-right: 1px solid #dcece4;
  font-weight: 600;
}
.search-input {
  min-height: 40px;
  font-size: 26rpx;
}
.search-button {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 12rpx 28rpx;
  border-radius: 45rpx;
}
.discover {
  margin: 18rpx 0;
  padding: 16rpx 20rpx;
  border-radius: var(--radius-lg);
  gap: 12rpx;
}
.ask-ai {
  flex: 1;
  min-height: 32px;
  gap: 10rpx;
  font-weight: 650;
  font-size: 30rpx;
}
.advisor-icon {
  width: 56rpx;
  height: 56rpx;
}
.shortcut {
  background: #ffffffdb;
  border: 1px solid #dcece4;
  border-radius: 50rpx;
  padding: 10rpx 16rpx;
  font-size: var(--text-sm);
}
.sorting {
  margin: 20rpx 0 12rpx;
  white-space: nowrap;
}
.tools {
  gap: var(--space-2);
  font-size: 26rpx;
  color: var(--color-text-secondary);
}
.map-link {
  color: var(--g);
  font-weight: 600;
  padding: 12rpx 0;
}
.filter-entry {
  padding: 10rpx var(--space-2);
  border: 1px solid #c5ddd6;
  color: var(--color-primary-hover);
  border-radius: 50rpx;
}
.chip {
  padding: 12rpx 0;
  text-align: center;
  flex: 1;
  font-size: 26rpx;
}
.chip:last-child {
  flex: 1.45;
}
.chip.active, .applied {
  background: var(--g);
  color: white;
  font-weight: 600;
}
.types {
  margin: 0 0 20rpx;
}
.hero {
  height: 274rpx;
  position: relative;
  overflow: hidden;
  border-radius: 28rpx;
}
.hero-image {
  width: 100%;
  height: 100%;
}
.shade {
  position: absolute;
  inset: 0;
  background: linear-gradient(transparent 16%, #12271fce);
  padding: 22rpx 26rpx;
  color: white;
  font-size: 24rpx;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  justify-content: flex-end;
}
.shade .tag {
  position: absolute;
  top: 20rpx;
  left: 24rpx;
  background: var(--color-surface);
  padding: 6rpx 16rpx;
  border-radius: 12rpx;
}
.shade .title {
  width: 100%;
  margin: 0 0 4rpx;
  font-size: 36rpx;
}
</style>
