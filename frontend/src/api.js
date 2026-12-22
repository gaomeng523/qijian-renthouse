import { ref } from 'vue'
export let base = import.meta.env.VITE_API_BASE || 'http://127.0.0.1:18080'
// #ifdef H5
base = '/api'
// #endif
export function toast(title) {
  uni.showToast({ title: String(title), icon: 'none', duration: 2400 })
}
export function me() {
  return uni.getStorageSync('tenant') || {}
}
export function setMe(value) {
  if (value) uni.setStorageSync('tenant', value)
  else uni.removeStorageSync('tenant')
}
export function go(name) {
  uni.navigateTo({ url: '/pages/' + name })
}
export function tab(name) {
  uni.switchTab({ url: '/pages/' + name })
}
export function auth() {
  if (me().userId) return true
  go('login')
  return false
}
export function ask(content) {
  return new Promise((resolve) =>
    uni.showModal({
      title: '请确认',
      content,
      success: (r) => resolve(r.confirm),
      fail: () => resolve(false),
    }),
  )
}
export function task(fn) {
  const busy = ref(false),
    error = ref('')
  async function run(...args) {
    if (busy.value) return
    busy.value = true
    error.value = ''
    try {
      return await fn(...args)
    } catch (e) {
      error.value = e.message || '网络请求失败'
      toast(error.value)
    } finally {
      busy.value = false
    }
  }
  return { run, busy, error }
}
export function api(path, data, method = data ? 'POST' : 'GET') {
  const token = me().token
  return new Promise((resolve, reject) =>
    uni.request({
      url: base + path,
      method,
      data,
      timeout: 15000,
      header: token ? { Authorization: 'Bearer ' + token } : {},
      success: ({ data: r, statusCode }) => {
        if (statusCode === 401 || String(r?.code).startsWith('401')) {
          if (token && token === me().token) setMe(null)
          reject(Error('请重新登录'))
          return
        }
        if (r?.code !== 200000) return reject(Error(r?.msg || '服务暂不可用'))
        resolve(r.data)
      },
      fail: () => reject(Error('无法连接服务，请检查网络和网关地址')),
    }),
  )
}
export function dateKey(n = 0) {
  const d = new Date()
  d.setDate(d.getDate() + n)
  return [
    d.getFullYear(),
    String(d.getMonth() + 1).padStart(2, '0'),
    String(d.getDate()).padStart(2, '0'),
  ].join('-')
}
export function contact() {
  return { name: me().nickName || me().userName || '', phone: me().phone || '', remark: '' }
}
export function validate(c) {
  if (!c.name.trim() || !/^1\d{10}$/.test(c.phone)) throw Error('请填写姓名和有效的手机号码')
}
export function photo(src) {
  return src && !src.includes('example.com/') ? src : '/static/room.jpg'
}
