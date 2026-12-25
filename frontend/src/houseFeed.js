import { ref } from 'vue'
import { api, auth, me, task } from './api'
import { display } from './shared'

// 两个页面共用同一份结果。翻页只使用上次提交的查询，不读取输入框或筛选草稿。
export const list = ref([])
export const loading = ref(false)
export const error = ref('')
export const more = ref(false)
export const likes = ref([])
export const summary = ref('')
let params = {}
let page = 0
let ticket = 0

export function search(filters, label) {
  params = filters
  summary.value = label
  page = 0
  list.value = []
  more.value = false
  return fetchPage(1)
}

export function loadMore() {
  if (more.value && !loading.value) return fetchPage(page + 1)
}

async function fetchPage(n) {
  const id = ++ticket
  loading.value = true
  error.value = ''
  try {
    const data = await api('/portal/home/nologin/houses', { ...params, pageNo: n, pageSize: 12 })
    if (id !== ticket) return
    list.value = list.value.concat((data.list || []).map(display))
    page = n
    more.value = n < data.totalPages
  } catch (e) {
    if (id === ticket) error.value = e.message
  } finally {
    if (id === ticket) loading.value = false
  }
}

export function retry() {
  if (!loading.value) return fetchPage(page + 1)
}

export async function favorites() {
  likes.value = me().userId
    ? (await api('/order/favorite/list?userId=' + me().userId)).map((v) => String(v.houseId))
    : []
}
export const { run: like } = task(async (houseId) => {
  if (auth()) {
    await api('/order/favorite/toggle', { houseId, userId: me().userId })
    await favorites()
  }
})
