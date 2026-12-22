<script setup>
import { ref, computed } from 'vue';
import { onShow, onReachBottom, onPullDownRefresh, onLoad } from '@dcloudio/uni-app';
import { api, me, go, task, auth, photo } from '../api';
import { display, applyDict, dict } from '../shared';
import HomeCard from '../components/HomeCard.vue';
const list = ref([]),
  likes = ref([]),
  cities = ref([{ name: '全国' }]),
  city = ref(0),
  keyword = ref(''),
  type = ref(''),
  sort = ref(0),
  room = ref(''),
  max = ref(''),
  more = ref(false),
  subway = ref(false),
  show = ref(false),
  failedPhoto = ref(false);
const mapMode = ref(false),
  selected = ref(0);
const mapped = computed(() => list.value.filter((h) => Number(h.latitude) && Number(h.longitude)));
const markers = computed(() =>
  mapped.value.map((h, i) => ({
    id: i + 1,
    latitude: Number(h.latitude),
    longitude: Number(h.longitude),
    iconPath: '/static/0s.png',
    width: 24,
    height: 24,
    callout: {
      content: '¥' + h.price,
      display: 'ALWAYS',
      color: '#ffffff',
      bgColor: '#008572',
      padding: 5,
      borderRadius: 6,
    },
  })),
);
const sorts = ['综合排序', '租金升序', '租金降序', '面积优先', '最新发布'];
let page = 0,
  ticket = 0;
const loading = ref(false),
  error = ref('');
const featured = computed(
  () =>
    !keyword.value &&
    !type.value &&
    !room.value &&
    !max.value &&
    !subway.value &&
    !sort.value &&
    list.value.length > 1,
);
const results = computed(() => (featured.value ? list.value.slice(1) : list.value));
async function load(append = false) {
  if (append && (!more.value || loading.value)) return;
  selected.value = 0;
  const id = ++ticket,
    n = append ? page + 1 : 1;
  loading.value = true;
  error.value = '';
  if (!append) {
    list.value = [];
    failedPhoto.value = false;
  }
  try {
    const p = {
      pageNo: n,
      pageSize: 12,
      cityId: cities.value[city.value]?.id,
      keyword: keyword.value.trim(),
      rentType: type.value,
      roomNum: room.value,
      sortBy: ['', 'price_asc', 'price_desc', 'area_desc', 'newest'][sort.value],
    };
    if (max.value) p.maxPrice = Number(max.value);
    if (subway.value) p.tags = ['subway'];
    const data = await api('/portal/home/nologin/houses', p);
    if (id !== ticket) return;
    list.value = list.value.concat((data.list || []).map(display));
    page = n;
    more.value = n < data.totalPages;
  } catch (e) {
    if (id === ticket) error.value = e.message;
  } finally {
    if (id === ticket) loading.value = false;
    uni.stopPullDownRefresh();
  }
}
async function favorites() {
  likes.value = me().userId
    ? (await api('/order/favorite/list?userId=' + me().userId)).map((v) => String(v.houseId))
    : [];
}
const { run: like } = task(async (houseId) => {
  if (auth()) {
    await api('/order/favorite/toggle', { houseId, userId: me().userId });
    await favorites();
  }
});
function reset() {
  room.value = '';
  max.value = '';
  subway.value = false;
  type.value = '';
  keyword.value = '';
  sort.value = 0;
  show.value = false;
  load();
}
onLoad(() => {
  api('/portal/home/nologin/hot_cities')
    .then((d) => cities.value.push(...d))
    .catch(() => {});
  api('/portal/home/nologin/dicts')
    .then(applyDict)
    .catch(() => {});
});
onShow(() => {
  favorites().catch(() => (likes.value = []));
  load();
});
onReachBottom(() => load(true));
onPullDownRefresh(() => load());
</script>
<template>
  <view class="wrap paper">
    <view class="line"
      ><picker
        mode="selector"
        :range="cities"
        range-key="name"
        @change="
          city = Number($event.detail.value);
          load();
        "
        ><view class="name">{{ cities[city].name }} ▾</view></picker
      ><view class="row">
        <!-- #ifdef MP-WEIXIN -->
        <text class="link" @tap="mapMode = !mapMode">{{ mapMode ? '列表找房' : '地图找房' }}</text>
        <!-- #endif -->
        <text class="link" @tap="show = !show">{{ show ? '收起筛选' : '更多筛选' }}</text></view
      ></view
    >
    <view class="row search"
      ><input
        class="fill"
        placeholder="搜索小区、区域或房源特色"
        confirm-type="search"
        v-model="keyword"
        @confirm="load()"
      /><button class="primary" @tap="load()">搜索</button></view
    >
    <view v-if="show" class="card"
      ><view class="chips"
        ><text
          class="chip"
          v-for="(v, k) in dict.roomNum"
          :class="{ active: room === k }"
          :key="k"
          @tap="room = room === k ? '' : k"
          >{{ v }}</text
        ></view
      ><view class="field">最高月租<input type="number" v-model="max" placeholder="不限" /></view
      ><view class="line"
        ><text class="chip" :class="{ active: subway }" @tap="subway = !subway">近地铁</text
        ><text @tap="reset">重置</text
        ><button
          class="primary"
          @tap="
            show = false;
            load();
          "
        >
          确定
        </button></view
      ></view
    >
    <view v-if="featured && !mapMode" class="hero" @tap="go('detail?id=' + list[0].id)"
      ><image
        mode="aspectFill"
        :src="failedPhoto ? '/static/room.jpg' : photo(list[0].coverImage)"
        @error="failedPhoto = true"
      /><view class="shade"
        ><text class="tag">{{
          failedPhoto || photo(list[0].coverImage) === '/static/room.jpg' ? '示意图' : '推荐房源'
        }}</text
        ><view class="title cut">{{ list[0].title }}</view
        >{{ list[0].regionName }}　/　{{ list[0].area }}㎡　/　¥{{ list[0].price }} 每月</view
      ></view
    >
    <view class="line"
      ><view class="title">{{ featured ? '为你推荐' : '房源列表' }}</view
      ><picker
        :range="sorts"
        @change="
          sort = Number($event.detail.value);
          load();
        "
        ><text class="sub">{{ sorts[sort] }} ↓</text></picker
      ></view
    >
    <view class="chips"
      ><text
        v-for="(v, k) in {
          all: '全部',
          whole: '整租',
          shared: '合租',
          apartment: '公寓',
          individual: '个人房源',
        }"
        :key="k"
        class="chip"
        :class="{ active: (type || 'all') === k }"
        @tap="
          type = k === 'all' ? '' : k;
          load();
        "
        >{{ v }}</text
      ></view
    >
    <!-- #ifdef MP-WEIXIN -->
    <view v-if="mapMode">
      <template v-if="mapped.length">
        <map
          style="width: 100%; height: 650rpx"
          :latitude="markers[selected].latitude"
          :longitude="markers[selected].longitude"
          :markers="markers"
          :scale="12"
          @markertap="selected = $event.detail.markerId - 1"
          @callouttap="selected = $event.detail.markerId - 1"
        />
        <view class="sub">已加载 {{ mapped.length }} 套有坐标的房源，点击房租标记查看。</view>
        <HomeCard
          :key="mapped[selected].id"
          :item="mapped[selected]"
          :liked="likes.includes(String(mapped[selected].id))"
          @like="like(mapped[selected].id)"
        /> </template
      ><view v-else-if="list.length" class="empty">当前房源暂无坐标</view></view
    >
    <!-- #endif -->
    <view v-if="!mapMode"
      ><HomeCard
        v-for="h in results"
        :key="h.id"
        :item="h"
        :liked="likes.includes(String(h.id))"
        @like="like(h.id)"
    /></view>
    <view class="empty" v-if="error" @tap="load()">{{ error }}，点击重试</view
    ><view class="empty" v-else-if="loading">加载中…</view
    ><view class="empty" v-else-if="!list.length" @tap="reset">暂无匹配房源，点击清空筛选</view
    ><view class="sub" v-else-if="more" @tap="load(true)">继续加载</view>
  </view>
</template>
<style scoped>
.search {
  padding: 10rpx 10rpx 10rpx 28rpx;
  background: #eff4f0;
  border-radius: 26rpx;
  margin: 22rpx 0 30rpx;
}
.search button {
  padding: 12rpx 28rpx;
}
.hero {
  height: 380rpx;
  position: relative;
  overflow: hidden;
  border-radius: 34rpx;
}
.hero image {
  width: 100%;
  height: 100%;
}
.shade {
  position: absolute;
  inset: 0;
  background: linear-gradient(transparent 26%, #12271fcc);
  padding: 30rpx;
  color: white;
  font-size: 24rpx;
}
.shade .title {
  margin: 156rpx 0 6rpx;
}
.shade .tag {
  background: #fffefa;
  padding: 7rpx 16rpx;
  border-radius: 12rpx;
}
.chip {
  padding: 12rpx 18rpx;
}
</style>
