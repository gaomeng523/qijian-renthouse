<script setup>
import { ref } from 'vue';
import { api, task, setMe, toast, tab } from '../api';
import { onUnload } from '@dcloudio/uni-app';
const phone = ref(''),
  code = ref(''),
  time = ref(0),
  demo = ref(false);
let timer;
// #ifdef H5
uni.request({ url: '/mode.json', success: (r) => (demo.value = !!r.data?.demo) });
// #endif
function check() {
  if (!/^1\d{10}$/.test(phone.value)) throw Error('请检查手机号码');
}
const { run: send, busy: sending } = task(async () => {
  check();
  await api('/portal/user/send_code?phone=' + phone.value);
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
    if (!code.value) throw Error('请输入验证码');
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
  <view class="wrap paper"
    ><view class="title">欢迎来到栖间</view>
    <view v-if="demo" class="sub">本地演示 · 使用虚构租客资料</view>
    <template v-else
      ><view class="field"
        ><input type="number" v-model="phone" maxlength="11" placeholder="请输入手机号码" /></view
      ><view class="field"
        ><input type="number" v-model="code" maxlength="6" placeholder="短信验证码" /><button
          class="soft"
          :disabled="sending || time > 0"
          @tap="send()"
        >
          {{ time ? time + ' 秒后重试' : '获取验证码' }}
        </button></view
      ></template
    >
    <button class="primary big" :disabled="busy" @tap="login()">
      {{ demo ? '体验租客账号' : '登录 / 注册' }}
    </button></view
  >
</template>
