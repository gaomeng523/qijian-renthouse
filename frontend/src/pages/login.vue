<script setup>
import { ref, watch } from 'vue';
import { api, task, setMe, toast, tab } from '../api';
import { onUnload } from '@dcloudio/uni-app';
const phone = ref(''),
  code = ref(''),
  time = ref(0),
  demo = ref(false);
let timer;
function resetCode() {
  clearInterval(timer);
  time.value = 0;
  code.value = '';
}
watch(phone, resetCode);
// #ifdef H5
uni.request({ url: '/mode.json', success: (r) => (demo.value = !!r.data?.demo) });
// #endif
function check() {
  if (!/^1\d{10}$/.test(phone.value)) throw Error('请检查手机号码');
}
const { run: send, busy: sending } = task(async () => {
  check();
  const target = phone.value;
  await api('/portal/user/send_code?phone=' + target);
  if (phone.value !== target) return;
  time.value = 60;
  timer = setInterval(() => {
    if (--time.value <= 0) clearInterval(timer);
  }, 1000);
  toast('验证码已发送');
});
onUnload(() => clearInterval(timer));
const { run: login, busy } = task(async () => {
  if (!demo.value) {
    check();
    if (!/^\d{4,6}$/.test(code.value)) throw Error('请输入 4 至 6 位数字验证码');
  }
  const { accessToken: token } = await api('/portal/user/login/code', {
    phone: phone.value,
    code: code.value,
  });
  setMe({ token });
  try {
    const u = await api('/portal/user/login_info/get');
    if (!u?.userId) throw Error('未取得用户信息');
    setMe({ ...u, token, phone: phone.value || '13800000001' });
    if (getCurrentPages().length > 1) uni.navigateBack();
    else tab('home');
  } catch (e) {
    setMe(null);
    throw e;
  }
});
</script>
<template>
  <view class="wrap login">
    <view class="card">
      <image src="/static/0s.png" class="brand" mode="aspectFit" />
      <view class="title">欢迎来到栖间</view>
      <view class="sub">收藏心仪房源，随时查看预约和租约</view>
      <view v-if="demo" class="demo">
        <view class="name">本地演示</view>
        使用虚构租客资料体验找房、看房和签约，无需填写真实手机号。
      </view>
      <template v-else>
        <view class="label">手机号码</view>
        <input type="number" v-model="phone" maxlength="11" placeholder="请输入手机号码" :disabled="busy" />
        <view class="label">短信验证码</view>
        <view class="row">
          <input class="fill" type="number" v-model="code" maxlength="6" placeholder="4 至 6 位数字" :disabled="busy" />
          <button class="code" :disabled="sending || time > 0 || busy" @tap="send()">
            {{ time ? time + ' 秒后重试' : '获取验证码' }}
          </button>
        </view>
      </template>
      <button class="primary big" :disabled="busy" @tap="login()">
        {{ demo ? '体验租客账号' : '登录 / 注册' }}
      </button>
    </view>
  </view>
</template>
<style scoped>
.login {
  color: var(--color-text);
  padding-top: 8vh;
  padding-bottom: calc(var(--space-5) + env(safe-area-inset-bottom, 0px));
}
.card {
  padding: var(--space-5) var(--space-4);
  text-align: center;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
}
.brand { width: 76rpx; height: 76rpx; }
.title { font-size: var(--heading-md); margin: var(--space-2) 0 var(--space-1); }
.sub { color: var(--color-text-tertiary); }
.demo, .label { text-align: left; margin-top: var(--space-4); }
.demo {
  background: var(--color-info-bg);
  color: var(--color-text-secondary);
  border-radius: var(--radius-sm);
  padding: var(--space-3);
  font-size: var(--text-md);
}
.name { margin-bottom: var(--space-1); color: var(--color-info-fg); }
.label { margin-bottom: var(--space-2); font-weight: 600; }
input, button {
  min-height: 40px;
  height: 88rpx;
  padding: 0 var(--space-3);
  border-radius: var(--radius-sm);
}
input {
  text-align: left;
  background: var(--color-surface-muted);
  border: 1px solid var(--color-border);
}
button { display: flex; align-items: center; justify-content: center; }
.code {
  background: var(--color-surface);
  border: 1px solid var(--color-primary-border);
  color: var(--color-primary);
}
.big { font-size: var(--text-lg); border-radius: var(--radius-lg); }
</style>
