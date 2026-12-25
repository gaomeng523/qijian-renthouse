<script setup>
import { computed, ref, watch, onUnmounted } from 'vue';
import { me, setMe, api, task } from '../api';

const user = me();
const name = ref(user.nickName || user.userName || '');
const image = ref(user.avatar || '');
const url = computed(() => image.value.trim());
const preview = ref('');
const failed = ref(false);
const loaded = ref(false);
const valid = computed(() => /^https?:\/\/[^\s/?#]+(?:[/?#][^\s]*)?$/i.test(url.value));
let timer;
watch(url, (value) => {
  clearTimeout(timer);
  preview.value = '';
  failed.value = false;
  loaded.value = false;
  if (valid.value) {
    timer = setTimeout(() => { preview.value = value; }, 300);
  }
}, { immediate: true });
onUnmounted(() => clearTimeout(timer));

const { run: save, busy } = task(async () => {
  const nickName = name.value.trim();
  const avatar = url.value;
  if (!nickName) throw Error('请填写昵称');
  if (avatar && !valid.value) throw Error('请填写有效的头像地址');
  if (avatar && avatar !== user.avatar && !loaded.value)
    throw Error(failed.value ? '头像加载失败，请更换地址' : '头像加载中，请稍候');
  await api('/portal/user/edit', { userId: user.userId, nickName, avtar: avatar });
  setMe({ ...user, nickName, avatar });
  uni.switchTab({
    url: '/pages/mine',
    success: () => uni.showToast({ title: '资料已保存', icon: 'success' }),
  });
});
</script>
<template>
  <view class="wrap profile">
    <view class="portrait">
      <image v-if="preview && !failed" :key="preview" class="avatar" mode="aspectFill"
        :src="preview" @error="failed = true" @load="loaded = true" />
      <view v-else class="avatar fallback">栖</view>
      <view class="sub">头像预览</view>
    </view>
    <view class="card">
      <view class="line">
        <text class="label">昵称</text>
        <text class="counter">{{ name.length }}/24</text>
      </view>
      <input class="editor" v-model="name" :disabled="busy" maxlength="24" placeholder="请输入昵称" />
      <view class="line address">
        <text class="label">头像地址</text>
        <text v-if="image && !busy" class="link tap-target" @tap="image = ''">清空</text>
      </view>
      <input class="editor" v-model="image" :disabled="busy" maxlength="255" placeholder="https://…" />
      <view v-if="url && !valid" class="sub warning">请输入以 http:// 或 https:// 开头的图片地址</view>
      <view v-else-if="failed" class="sub warning">图片加载失败，请检查地址或清空后使用默认头像</view>
      <view v-else class="sub">粘贴图片链接即可预览，留空使用默认头像</view>
    </view>
    <button class="primary big save" :disabled="busy" @tap="save()">{{ busy ? '保存中…' : '保存' }}</button>
  </view>
</template>
<style scoped>
.profile {
  background: linear-gradient(#e1f5ee, transparent 440rpx);
  padding-bottom: calc(48rpx + env(safe-area-inset-bottom, 0px));
}
.portrait {
  padding: 24rpx 0 28rpx;
  text-align: center;
}
.avatar {
  display: block;
  width: 156rpx;
  height: 156rpx;
  margin: 0 auto 18rpx;
  border: 6rpx solid white;
  box-shadow: 0 8rpx 24rpx #00635417;
}
.fallback {
  line-height: 144rpx;
  font-size: 68rpx;
  color: white;
  background: linear-gradient(145deg, #1cb49a, #006d5d);
}
.label {
  font-size: 30rpx;
  font-weight: 600;
}
.counter, .link {
  font-size: 26rpx;
}
.counter { color: var(--color-text-tertiary); }
.address { margin-top: 32rpx; }
.editor {
  margin-top: 14rpx;
  padding: 0 22rpx;
  height: 90rpx;
  border-radius: 18rpx;
  background: #f4f7f6;
  font-size: 28rpx;
}
.warning { color: var(--color-danger-fg); }
.save {
  margin-top: 36rpx;
  border-radius: 48rpx;
}
</style>
