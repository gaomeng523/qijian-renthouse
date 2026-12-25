<script setup>
import { computed, ref, watch } from 'vue';
import { go, photo } from '../api';
import { dict } from '../shared';

const props = defineProps({
  item: { type: Object, required: true },
  meta: String,
  favorite: Boolean,
  clickable: { type: Boolean, default: true },
  showLike: Boolean,
  liked: Boolean,
});
defineEmits(['like']);

const priceChanged = computed(() => {
  const { currentPrice, housePrice } = props.item;
  return props.favorite && currentPrice != null && housePrice != null && Number(currentPrice) !== Number(housePrice);
});
const broken = ref(false);
watch([() => props.item, () => props.item.coverImage], () => {
  broken.value = false;
});
const cover = computed(() => (broken.value ? '/static/room.jpg' : photo(props.item.coverImage)));
const title = computed(() => {
  const h = props.item;
  return h.title || h.houseTitle || h.communityName || '房源详情';
});
const subtitle = computed(() => {
  const h = props.item;
  return [
    h.regionName || h.cityName,
    h.communityName && !title.value.includes(h.communityName) && h.communityName,
    h.roomNumName || h.roomNumText || dict.roomNum[h.roomNum],
    h.area && h.area + '㎡',
  ]
    .filter(Boolean)
    .join(' · ');
});
const tags = computed(() => {
  const h = props.item;
  const features = h.tagNames?.length ? h.tagNames : h.tags || [];
  return [h.rentTypeName || h.rentTypeText || dict.rentType[h.rentType], ...features].filter(Boolean).slice(0, 3);
});
function openDetail() {
  if (props.clickable) go('detail?id=' + (props.item.houseId ?? props.item.id));
}
</script>
<template>
  <view class="listing" @tap="openDetail">
    <view class="thumbnail">
      <image class="cover" mode="aspectFill" :src="cover" @error="broken = true" />
      <text v-if="item.currentStatus && item.currentStatus !== 'UP'" class="availability"
        :class="{ renting: item.currentStatus === 'RENTING' }">{{ item.currentStatus === 'RENTING' ? '出租中' : '已下架' }}</text>
      <text v-if="cover === '/static/room.jpg'" class="sample">示意图</text>
    </view>
    <view class="details fill">
      <view class="listing-title cut">{{ title }}</view>
      <view v-if="subtitle" class="meta cut">{{ subtitle }}</view>
      <view v-if="tags.length || meta" class="features">
        <text v-for="tag in tags" :key="tag" class="feature cut">{{ tag }}</text>
        <text v-if="meta" class="caption">{{ meta }}</text>
      </view>
      <view class="line">
        <view class="rent">
          ¥{{ item.currentPrice ?? item.price ?? item.housePrice ?? '—' }}
          <text class="rent-unit">/月</text>
        </view>
        <button
          v-if="showLike"
          class="heart"
          :class="{ liked }"
          :aria-label="liked ? '取消收藏' : '收藏房源'"
          @tap.stop="$emit('like')"
        >
          {{ liked ? '♥' : '♡' }}
        </button>
        <slot />
      </view>
      <view v-if="priceChanged" class="caption">收藏时 ¥{{ item.housePrice }}</view>
    </view>
  </view>
</template>
<style scoped>
.listing {
  display: flex;
  align-items: center;
  gap: 20rpx;
  padding: 20rpx;
  margin-bottom: var(--space-2);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  color: var(--color-text);
  line-height: 1.3;
}
.thumbnail {
  position: relative;
  flex: none;
  width: 208rpx;
  height: 168rpx;
}
.cover {
  width: 100%;
  height: 100%;
  border-radius: var(--radius-sm);
}
.sample {
  position: absolute;
  bottom: var(--space-1);
  left: var(--space-1);
}
.details {
  display: flex;
  flex-direction: column;
  min-height: 168rpx;
  justify-content: space-between;
  gap: 6rpx;
}
.listing-title {
  font-size: var(--text-lg);
  font-weight: 600;
}
.meta {
  font-size: var(--text-sm);
  color: var(--color-text-secondary);
}
.features {
  display: flex;
  align-items: center;
  gap: var(--space-1);
}
.caption {
  min-width: 0;
  font-size: 22rpx;
  color: var(--color-text-tertiary);
  font-variant-numeric: tabular-nums;
}
.feature,
.sample {
  min-width: 0;
  padding: 3rpx var(--space-1);
  font-size: 22rpx;
  border-radius: 8rpx;
  color: var(--color-text-secondary);
  background: var(--gray-100);
}
.rent {
  color: var(--color-price);
  font-size: 34rpx;
  font-weight: bold;
  font-variant-numeric: tabular-nums;
  min-width: 0;
  overflow-wrap: anywhere;
}
.rent-unit {
  margin-left: 4rpx;
  font-size: var(--text-sm);
  font-weight: 400;
}
.heart {
  flex: none;
  width: 72rpx;
  height: 72rpx;
  min-width: 40px;
  min-height: 40px;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  line-height: 1;
  font-size: 46rpx;
  color: var(--gray-500);
  background: transparent;
}
.liked {
  color: var(--color-danger-fg);
}
.availability {
  position: absolute;
  top: var(--space-1);
  left: var(--space-1);
  padding: 4rpx var(--space-2);
  font-size: var(--text-sm);
  border-radius: var(--radius-sm);
  color: var(--color-neutral-fg);
  background: var(--color-neutral-bg);
}
.renting {
  color: var(--color-info-fg);
  background: var(--color-info-bg);
}
</style>
