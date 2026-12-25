<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue';
import {
  Smartphone,
  House,
  CalendarDays,
  Building2,
  Users,
  Receipt,
  MessageCircle,
  Wrench,
  FileText,
  Settings,
  Search,
  LogOut,
  RefreshCw,
  Clock,
  Check,
  X,
  Plus,
  LayoutDashboard,
  Sparkles,
} from 'lucide-vue-next';
import { api } from './api';
import { labels, dict, query, applyDict, peer } from '../src/shared';
import AiCenter from './AiCenter.vue';
import ChatDrawer from './ChatDrawer.vue';
import UiMetricCard from './ui/UiMetricCard.vue';
import Editor from './Editor.vue';
import DetailDrawer from './DetailDrawer.vue';
import UiButton from './ui/UiButton.vue';
import UiInput from './ui/UiInput.vue';
import UiStatusTag from './ui/UiStatusTag.vue';
import UiTable from './ui/UiTable.vue';
import UiTabs from './ui/UiTabs.vue';
import { statusTone } from './ui/status';
import { displayLabel, formatAmount, maskPhone } from './format';
const detailKinds = {
  0: 'appointment',
  2: 'tenant',
  3: 'rental',
  4: 'bill',
  5: 'repair',
  7: 'argument',
};
const demo = ref(false),
  user = ref(),
  phone = ref(''),
  password = ref(''),
  busy = ref(false),
  error = ref(''),
  listError = ref(''),
  hasMoreChat = ref(false),
  loadingOlder = ref(false),
  loading = ref(false),
  rows = ref([]),
  page = ref(1),
  count = ref(0),
  kw = ref(''),
  status = ref(''),
  selected = ref(),
  editor = ref(),
  note = ref(''),
  chat = ref([]),
  text = ref(''),
  summary = ref([]);
const menu = [
  [
    '看房预约',
    CalendarDays,
    '/order/appointment/list',
    ['PENDING', 'CONFIRMED', 'COMPLETED', 'CANCELLED'],
    { houseTitle: '预约房源', userName: '预约人', userPhone: '联系电话', appointTime: '看房时间' },
  ],
  [
    '房源管理',
    Building2,
    '/house/admin/list',
    ['UP', 'DOWN', 'RENTING'],
    { title: '房源', cityName: '城市', rentType: '类型', area: '面积 ㎡', price: '月租金 ¥' },
  ],
  [
    '租客管理',
    Users,
    '/admin/app_user/list/search',
    [],
    { userId: '用户编号', nickName: '昵称', phoneNumber: '手机号' },
  ],
  [
    '租赁订单',
    FileText,
    '/order/rental/list',
    ['PENDING_PAY', 'ACTIVE', 'TERMINATED', 'CANCELLED'],
    {
      orderNo: '订单编号',
      houseTitle: '房源',
      tenantName: '租客',
      monthlyRent: '月租 ¥',
      startDate: '起租日期',
    },
  ],
  [
    '租金账单',
    Receipt,
    '/order/bill/list',
    ['UNPAID', 'PAID', 'CANCELLED'],
    { orderNo: '订单编号', billTitle: '账单', amount: '金额 ¥', dueDate: '到期日' },
  ],
  [
    '服务工单',
    Wrench,
    '/order/repair/list',
    ['PENDING', 'PROCESSING', 'RESOLVED', 'REJECTED'],
    { title: '标题', type: '类别', userName: '提交人', createTime: '提交时间' },
  ],
  [
    '在线咨询',
    MessageCircle,
    '/chat/session/list',
    [],
    { houseTitle: '咨询房源', userName: '咨询人', lastMessage: '最新消息', lastTime: '时间' },
  ],
  [
    '系统参数',
    Settings,
    '/admin/argument/list',
    [],
    { name: '参数名', configKey: '标识', remark: '备注' },
  ],
  ['工作台', LayoutDashboard],
  ['AI 中心', Sparkles],
];
const index = ref(0),
  current = computed(() => menu[index.value]),
  remote = computed(() => [1, 2, 7].includes(index.value));
const filtered = computed(() =>
  remote.value
    ? rows.value
    : rows.value.filter(
        (r) =>
          (!status.value || status.value === r.status) &&
          Object.keys(current.value[4] || {}).some((k) =>
            String(r[k] ?? '').includes(kw.value.trim()),
          ),
      ),
);
const pages = computed(() =>
  Math.max(1, Math.ceil((remote.value ? count.value : filtered.value.length) / 10)),
);
const shown = computed(() =>
  remote.value ? filtered.value : filtered.value.slice((page.value - 1) * 10, page.value * 10),
);
const caption = (k) => (index.value === 5 && k === 'PENDING' ? '待处理' : labels[k] || k);
const listTitles = [
  '预约记录',
  '房源列表',
  '租客列表',
  '订单列表',
  '账单明细',
  '工单列表',
  '咨询会话',
  '参数列表',
  '运营概览',
];
const searchHint = computed(
  () =>
    ({
      0: '搜索房源、姓名或手机号',
      1: '搜索房源',
      2: '昵称或完整手机号',
      7: '参数名',
    })[index.value] || '搜索列表',
);
const listTabs = computed(() =>
  ['', ...current.value[3]].map((value) => ({
    value,
    label: value ? caption(value) : '全部',
  })),
);
const amountKeys = ['price', 'monthlyRent', 'amount'];
const listColumns = computed(() => {
  const columns = Object.entries(current.value[4]).map(([key, label]) => ({
    key,
    label: displayLabel(label),
    align: key === 'area' || amountKeys.includes(key) ? 'right' : 'left',
  }));
  if (current.value[3].length) columns.push({ key: 'status', label: '状态', width: 120 });
  return columns;
});
const info = {
  id: '编号',
  houseId: '房源编号',
  remark: '备注',
  tenantPhone: '租客电话',
  leaseMonths: '租期（月）',
  endDate: '到期时间',
  deposit: '押金',
  totalAmount: '首期合计',
  contractRemark: '租赁备注',
  houseAddress: '房源地址',
  content: '工单描述',
  handleRemark: '处理意见',
  payTime: '支付时间',
  periodNo: '期数',
  createTime: '创建时间',
  status: '当前状态',
};
const queues = computed(() => summary.value.filter((s) => s.key === 'PENDING'));
let detailSeq = 0,
  chatPage = 1,
  seq = 0,
  interval;
async function run(fn) {
  if (busy.value) return;
  busy.value = true;
  error.value = '';
  try {
    await fn();
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
function logout() {
  sessionStorage.removeItem('token');
  user.value = null;
  rows.value = [];
  summary.value = [];
  close();
  seq++;
}
function close() {
  detailSeq++;
  error.value = '';
  chatPage = 1;
  hasMoreChat.value = loadingOlder.value = false;
  selected.value = null;
  editor.value = null;
  note.value = '';
  text.value = '';
  chat.value = [];
  clearInterval(interval);
}
async function login() {
  await run(async () => {
    if (!sessionStorage.token) {
      const token = await api('/admin/sys_user/login/password', {
        phone: phone.value,
        password: password.value,
      });
      sessionStorage.token = token.accessToken;
      password.value = '';
    }
    try {
      user.value = await api('/admin/sys_user/login_info/get');
    } catch (e) {
      logout();
      throw e;
    }
    api('/portal/home/nologin/dicts')
      .then(applyDict)
      .catch(() => {});
    await switchTo(0);
  });
}
async function switchTo(i, filter = '') {
  index.value = i;
  kw.value = '';
  status.value = filter;
  rows.value = [];
  count.value = 0;
  close();
  await load();
}
async function load(n = 1) {
  const ticket = ++seq;
  loading.value = true;
  error.value = '';
  listError.value = '';
  page.value = n;
  try {
    const i = index.value,
      params = { pageNo: n, pageSize: 10 },
      term = kw.value.trim();
    if (i === 9) return;
    if (i === 8) {
      const stats = await Promise.all(
        [0, 3, 4, 5].map(async (j, k) => {
          const list = await api(menu[j][2]),
            key = ['PENDING', 'ACTIVE', 'UNPAID', 'PENDING'][k],
            matches = list.filter((r) => r.status === key);
          return {
            index: j,
            key,
            title: ['待确认预约', '租赁中订单', '未支付账单', '待处理工单'][k],
            value: matches.length,
            preview: matches.slice(0, 5),
          };
        }),
      );
      if (ticket === seq) summary.value = stats;
      return;
    }
    let path = current.value[2],
      body;
    if (i === 1) path += '?' + query({ ...params, keyword: term, status: status.value });
    if (i === 2)
      body = {
        ...params,
        ...(term ? (/^\d+$/.test(term) ? { phoneNumber: term } : { nickName: term }) : {}),
      };
    if (i === 6) path += '?userId=' + user.value.userId;
    if (i === 7) path += '?' + query({ ...params, name: term });
    const data = await api(path, body);
    if (ticket !== seq) return;
    rows.value = data?.list || data || [];
    count.value = data?.totals ?? rows.value.length;
    if (page.value > pages.value) return load(pages.value);
  } catch (e) {
    if (ticket === seq) {
      rows.value = [];
      count.value = 0;
      listError.value = e.message;
    }
  } finally {
    if (ticket === seq) loading.value = false;
  }
}
async function update(r, key) {
  const i = index.value;
  if (!confirm('确定将此记录更新为「' + caption(key) + '」？')) return;
  await run(async () => {
    const path = {
      0: '/order/appointment/status',
      1: '/house/admin/status',
      5: '/order/repair/handle',
    }[i];
    const result = await api(path, {
      id: r.id,
      status: key,
      ...(i === 5 ? { handleRemark: note.value } : {}),
    });
    if (result === false) throw Error('记录未更新，请刷新');
    close();
    await load(page.value);
  });
}
async function history(pageNo = 1) {
  const s = selected.value,
    ticket = detailSeq;
  if (!s) return;
  try {
    const data = await api(
      '/chat/message/history?' + query({ sessionId: s.id, pageNo, pageSize: 50 }),
    );
    if (ticket !== detailSeq) return;
    // 翻页时可能收到新消息，按消息编号合并重叠页，轮询只刷新最新一页。
    const batch = data.list || [];
    const byId = new Map(chat.value.map((m) => [m.id, m]));
    for (const m of batch) byId.set(m.id, m);
    chat.value = [...byId.values()].sort((a, b) => a.id - b.id);
    chatPage = Math.max(chatPage, pageNo);
    hasMoreChat.value = data.totals > chat.value.length;
    const last = chat.value.at(-1);
    if (last && batch.some((m) => m.senderFrom === 'app' && !m.isRead)) {
      await api(
        '/chat/message/read?' +
          query({
            sessionId: s.id,
            userId: user.value.userId,
            lastMessageId: last.id,
          }),
        {},
      );
    }
  } catch (e) {
    if (ticket === detailSeq) error.value = e.message;
  }
}
async function loadOlderChat() {
  if (!hasMoreChat.value || loadingOlder.value) return;
  const ticket = detailSeq;
  loadingOlder.value = true;
  error.value = '';
  await history(chatPage + 1);
  if (ticket === detailSeq) loadingOlder.value = false;
}
async function open(r) {
  if (busy.value) return;
  const ticket = ++detailSeq,
    menuIndex = index.value;
  const currentDetail = () => ticket === detailSeq && menuIndex === index.value;
  error.value = '';
  if (menuIndex === 1) {
    try {
      const detail = await api('/house/admin/detail?id=' + r.id);
      if (currentDetail()) editor.value = detail;
    } catch (e) {
      if (currentDetail()) error.value = e.message;
    }
    return;
  }
  selected.value = r;
  if (menuIndex === 6) {
    await history();
    if (currentDetail()) interval = setInterval(() => history(), 6000);
  }
}
function showPending(i, item) {
  switchTo(i, 'PENDING');
  open(item);
}
function newHouse() {
  close();
  editor.value = { landlordId: user.value.userId, landlordName: user.value.nickName };
}
function send() {
  run(async () => {
    const s = selected.value,
      p = peer(s, 'sys');
    if (!text.value.trim()) return;
    await api('/chat/message/send', {
      sessionId: s.id,
      houseId: s.houseId,
      senderId: user.value.userId,
      senderName: user.value.nickName,
      receiverId: p.id,
      receiverName: p.name,
      content: text.value.trim(),
      msgType: 'TEXT',
    });
    if (selected.value !== s) return;
    text.value = '';
    await history();
  });
}
onMounted(async () => {
  window.addEventListener('expired', logout);
  try {
    demo.value = (await (await fetch('/mode.json')).json()).demo;
  } catch {}
  if (sessionStorage.token) login();
});
onUnmounted(() => {
  close();
  window.removeEventListener('expired', logout);
});
</script>
<template>
  <div v-if="!user" class="login">
    <form @submit.prevent="login">
      <h1><House /> 栖间</h1>
      <h2>登录运营中心</h2>
      <p v-if="demo">本地演示 · 请勿填写真实账号</p>
      <template v-else>
        <label
          >管理员手机号<UiInput
            required
            pattern="1[0-9]{10}"
            v-model="phone"
            autocomplete="username"
        /></label>
        <label
          >登录密码<UiInput
            type="password"
            required
            v-model="password"
            autocomplete="current-password"
        /></label>
      </template>
      <UiButton type="submit" :loading="busy">
        {{ busy ? '登录中…' : demo ? '进入演示后台' : '登录' }}
      </UiButton>
      <p v-if="error" class="error" role="alert">{{ error }}</p>
    </form>
  </div>
  <div v-else class="layout">
    <aside>
      <h1><House />栖间<small>租赁运营</small></h1>
      <small>工作空间</small>
      <button
        v-for="i in [8, 9, 0, 1, 2, 3, 4, 5, 6, 7]"
        :key="i"
        :class="{ active: i === index, intelligence: i === 9 }"
        :aria-current="i === index ? 'page' : undefined"
        @click="switchTo(i)"
      >
        <component :is="menu[i][1]" /><span>{{ menu[i][0] }}</span
        ><b v-if="i === 9">AI</b>
      </button>
    </aside>
    <main>
      <header>
        <div class="line">
          <small>运营中心　 /</small><strong>{{ current[0] }}</strong
          ><UiStatusTag :tone="demo ? 'neutral' : 'info'" dot>{{
            demo ? '本地演示' : '网关模式'
          }}</UiStatusTag>
        </div>
        <div class="line">
          <a v-if="demo" href="/preview" target="_blank" rel="noopener" class="preview"
            ><Smartphone />打开租客端</a
          >
          {{ user.nickName || user.userName }}
          <UiButton variant="secondary" size="sm" @click="logout"
            ><template #icon><LogOut /></template>退出</UiButton
          >
        </div>
      </header>
      <AiCenter v-if="index === 9" />
      <section v-else>
        <div class="ui-list-heading">
          <h2>{{ listTitles[index] }}</h2>
          <div class="ui-list-actions">
            <UiButton variant="secondary" @click="load(page)">
              <template #icon><RefreshCw /></template>刷新
            </UiButton>
            <UiButton v-if="index === 1" @click="newHouse">
              <template #icon><Plus /></template>新增房源
            </UiButton>
          </div>
        </div>
        <p
          v-if="!selected && !editor && (error || (index === 8 && listError))"
          class="ui-list-error"
          role="alert"
        >
          {{ error || listError }}
        </p>
        <template v-if="index === 8">
          <div class="ui-metrics">
            <UiMetricCard
              v-for="s in summary"
              :key="s.index"
              :label="s.title"
              :count="s.value"
              :tone="statusTone(s.key)"
              @click="switchTo(s.index, s.key)"
            >
              <template #icon><component :is="menu[s.index][1]" /></template>
            </UiMetricCard>
          </div>
          <div class="queues">
            <article v-for="s in queues" :key="s.index" class="ui-list-panel">
              <div class="ui-list-heading">
                <h3>{{ s.index === 0 ? '待确认看房预约' : '待处理服务工单' }}</h3>
                <UiButton variant="link" size="sm" @click="switchTo(s.index, s.key)"
                  >查看全部（{{ s.value }}）</UiButton
                >
              </div>
              <div v-for="item in s.preview" :key="item.id" class="queue-item">
                <div>
                  <strong>{{ s.index === 0 ? item.houseTitle : item.title }}</strong>
                  <small>{{
                    [item.userName, item.appointTime || item.createTime].filter(Boolean).join(' · ')
                  }}</small>
                </div>
                <UiButton variant="secondary" size="sm" @click="showPending(s.index, item)"
                  >查看</UiButton
                >
              </div>
              <p v-if="!s.value">暂无{{ s.title }}</p>
            </article>
          </div>
        </template>
        <template v-else>
          <div class="ui-metrics" v-if="index === 0">
            <UiMetricCard
              v-for="(v, i) in current[3]"
              :key="v"
              :label="caption(v)"
              :count="rows.filter((r) => r.status === v).length"
              :tone="statusTone(v)"
              :selected="status === v"
              @click="
                status = v;
                page = 1;
              "
            >
              <template #icon><component :is="[Clock, CalendarDays, Check, X][i]" /></template>
            </UiMetricCard>
          </div>
          <div class="ui-list-panel">
            <div class="ui-list-toolbar">
              <UiTabs v-model="status" :items="listTabs" aria-label="状态筛选" @activate="load()" />
              <form @submit.prevent="load()" class="ui-list-search">
                <UiInput
                  type="search"
                  v-model="kw"
                  :placeholder="searchHint"
                  :aria-label="searchHint"
                  @input="page = 1"
                >
                  <template #icon><Search aria-hidden="true" /></template>
                </UiInput>
                <UiButton type="submit">查询</UiButton>
              </form>
            </div>
            <UiTable
              :columns="listColumns"
              :rows="shown"
              :row-key="(row) => row.id || row.userId"
              :loading="loading"
              :error="listError"
              @retry="load(page)"
              loading-text="正在加载…"
              empty-text="暂无匹配记录"
            >
              <template #cell-title="{ row, value }">
                <div class="ui-list-title">
                  <img v-if="row.coverImage" :src="row.coverImage" alt="" />
                  {{ value ?? '—' }}
                </div>
              </template>
              <template #cell-rentType="{ value }">{{
                dict.rentType[value] ?? value ?? '—'
              }}</template>
              <template #cell-type="{ value }">{{ labels[value] ?? value ?? '—' }}</template>
              <template #cell-userPhone="{ value }">{{ maskPhone(value) }}</template>
              <template #cell-phoneNumber="{ value }">{{ maskPhone(value) }}</template>
              <template v-for="key in amountKeys" :key="key" #[`cell-${key}`]="{ value }">
                {{ formatAmount(value) ?? '—' }}
              </template>
              <template #cell-status="{ value }">
                <UiStatusTag v-if="value" :tone="statusTone(value)" dot>{{
                  caption(value)
                }}</UiStatusTag>
                <template v-else>—</template>
              </template>
              <template #actions="{ row: r }">
                <div class="ui-row-actions">
                  <UiButton variant="link" size="sm" @click="open(r)">
                    {{ index === 1 ? '编辑' : index === 6 ? '回复' : '详情' }}
                  </UiButton>
                  <UiButton
                    v-if="index === 0 && ['PENDING', 'CONFIRMED'].includes(r.status)"
                    variant="secondary"
                    size="sm"
                    @click="update(r, r.status === 'PENDING' ? 'CONFIRMED' : 'COMPLETED')"
                  >
                    {{ r.status === 'PENDING' ? '确认预约' : '完成看房' }}
                  </UiButton>
                  <UiButton
                    v-if="index === 1 && r.status !== 'RENTING'"
                    variant="secondary"
                    size="sm"
                    @click="update(r, r.status === 'UP' ? 'DOWN' : 'UP')"
                  >
                    {{ r.status === 'UP' ? '下架' : '上架' }}
                  </UiButton>
                </div>
              </template>
            </UiTable>
            <div v-if="!listError && !loading" class="ui-list-pager">
              共 {{ remote ? count : filtered.length }} 条记录
              <div class="ui-list-actions">
                <UiButton
                  variant="secondary"
                  size="sm"
                  :disabled="page <= 1"
                  @click="load(page - 1)"
                  >上一页</UiButton
                >
                {{ page }} / {{ pages }}
                <UiButton
                  variant="secondary"
                  size="sm"
                  :disabled="page >= pages"
                  @click="load(page + 1)"
                  >下一页</UiButton
                >
              </div>
            </div>
          </div>
        </template>
        <p v-if="index === 8 && loading" class="ui-dashboard-loading" role="status">正在加载…</p>
      </section>
    </main>
    <DetailDrawer
      v-if="selected && detailKinds[index]"
      v-model:note="note"
      :kind="detailKinds[index]"
      :title="current[0] + '详情'"
      :record="selected"
      :fields="{ ...info, ...current[4] }"
      :status-text="caption(selected.status)"
      :busy="busy"
      :error="error"
      @update-status="update(selected, $event)"
      @close="close"
    />
    <ChatDrawer
      v-else-if="index === 6 && selected"
      :key="selected.id"
      v-model:text="text"
      :selected="selected"
      :chat="chat"
      :has-more="hasMoreChat"
      :loading-older="loadingOlder"
      @older="loadOlderChat"
      :busy="busy"
      :error="error"
      @send="send"
      @close="close"
    />
    <Editor
      v-if="editor"
      :key="editor.id ?? 'new'"
      :house="editor"
      @close="close"
      @saved="
        close();
        load(page);
      "
    />
  </div>
</template>

<style scoped>
.ui-metrics {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--space-3);
  margin-bottom: var(--space-3);
}
.ui-dashboard-loading,
.ui-list-error {
  font: var(--font-regular) var(--text-md) / var(--line-md) var(--font-sans);
}
.ui-dashboard-loading {
  margin: var(--space-0);
  color: var(--color-text-tertiary);
}
.ui-list-heading,
.ui-list-toolbar,
.ui-list-pager,
.ui-list-actions,
.ui-row-actions,
.ui-list-title,
.ui-list-search {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}
.ui-list-heading,
.ui-list-toolbar,
.ui-list-pager {
  justify-content: space-between;
  flex-wrap: wrap;
  gap: var(--space-3);
}
.ui-list-heading {
  margin-bottom: var(--space-3);
}
.queues {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-3);
}
.queues h3 {
  font-size: var(--text-lg);
  margin: 0;
}
.queue-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: var(--space-2);
  overflow-wrap: anywhere;
  padding-block: var(--space-3);
  border-top: 1px solid var(--color-border);
}
.queue-item small {
  display: block;
  margin-top: var(--space-1);
}
.queues p {
  text-align: center;
  color: var(--color-text-tertiary);
  padding-block: var(--space-4);
}
.ui-list-heading h2 {
  margin: var(--space-0);
  font: var(--font-semibold) var(--heading-md) / var(--line-heading-md) var(--font-sans);
  color: var(--color-text);
}
.ui-list-panel {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  padding: var(--space-4);
  font: var(--font-regular) var(--text-md) / var(--line-md) var(--font-sans);
  color: var(--color-text);
}
.ui-list-toolbar {
  margin-bottom: var(--space-3);
}
.ui-list-search .ui-input {
  width: 240px;
}
@media (max-width: 1160px) {
  .ui-list-panel {
    padding: var(--space-3);
  }
  .ui-list-search .ui-input {
    width: 200px;
  }
}
.ui-list-panel :deep(td) {
  height: calc(2 * var(--space-5));
}
.ui-list-panel :deep(.ui-actions) {
  width: 1%;
  text-align: left;
}
.ui-row-actions {
  gap: var(--space-3);
}
.ui-list-title img {
  width: 64px;
  height: var(--space-7);
  object-fit: cover;
  flex: none;
  margin: var(--space-0);
  border-radius: var(--radius-sm);
}
.ui-list-pager {
  margin-top: var(--space-3);
  color: var(--color-text-secondary);
}
.ui-list-error {
  margin: var(--space-0) var(--space-0) var(--space-3);
  color: var(--color-danger-fg);
}
</style>
