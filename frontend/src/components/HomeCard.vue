<script setup>
import { go, photo } from '../api';
import { ref } from 'vue';
const broken = ref(false);
defineProps({ item: Object, liked: Boolean });
defineEmits(['like']);
</script>
<template>
  <view class="row listing" @tap="go('detail?id=' + item.id)"
    ><image
      class="cover"
      mode="aspectFill"
      :src="photo(item.coverImage)"
      @error="broken = true"
      v-if="!broken"
    /><image v-else class="cover" mode="aspectFill" src="/static/room.jpg" />
    <view class="fill"
      ><view class="line"
        ><view class="name cut fill">{{ item.communityName || item.title }}</view
        ><text class="heart" :class="{ red: liked }" @tap.stop="$emit('like')">{{
          liked ? '♥' : '♡'
        }}</text></view
      >
      <view class="sub cut"
        >{{ item.regionName || item.cityName }} · {{ item.roomNumName }} · {{ item.area || '—' }}㎡</view
      ><view class="row cut"
        ><text v-if="broken || photo(item.coverImage) === '/static/room.jpg'" class="tag">示意图</text
        ><text class="tag">{{ item.rentTypeName }}</text
        ><text class="tag" v-for="t in item.tagNames.slice(0, 2)" :key="t">{{ t }}</text></view
      ><view class="price">¥{{ item.price }}<text> /月</text></view></view
    ></view
  >
</template>
<style scoped>
.listing {
  padding: 26rpx 0;
  border-bottom: 1px solid #edf0ec;
  gap: 24rpx;
}
.cover {
  width: 232rpx;
  height: 210rpx;
  border-radius: 22rpx;
}
.heart {
  font-size: 44rpx;
  line-height: 1;
  color: #849691;
}
.red {
  color: #dc634d;
}
</style>
