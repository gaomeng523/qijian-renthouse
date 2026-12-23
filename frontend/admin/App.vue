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
import AiProfile from './AiProfile.vue';
import Editor from './Editor.vue';
const demo = ref(false),
  user = ref(),
  phone = ref(''),
  password = ref(''),
  busy = ref(false),
  error = ref(''),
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
let seq = 0,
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
async function switchTo(i) {
  index.value = i;
  kw.value = '';
  status.value = '';
  rows.value = [];
  count.value = 0;
  close();
  await load();
}
async function load(n = 1) {
  const ticket = ++seq;
  loading.value = true;
  error.value = '';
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
            key = ['PENDING', 'ACTIVE', 'UNPAID', 'PENDING'][k];
          return {
            index: j,
            key,
            title: ['待确认预约', '租赁中订单', '未支付账单', '待处理工单'][k],
            value: list.filter((r) => r.status === key).length,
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
      error.value = e.message;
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
async function history() {
  const s = selected.value;
  if (!s) return;
  const data = await api('/chat/message/history?sessionId=' + s.id + '&pageSize=100');
  if (selected.value !== s) return;
  chat.value = data.list || [];
  const last = chat.value[chat.value.length - 1];
  if (last && chat.value.some((m) => m.senderFrom === 'app' && !m.isRead))
    await api(
      '/chat/message/read?sessionId=' +
        s.id +
        '&userId=' +
        user.value.userId +
        '&lastMessageId=' +
        last.id,
      {},
    );
}
function open(r) {
  run(async () => {
    if (index.value === 1) {
      editor.value = await api('/house/admin/detail?id=' + r.id);
      return;
    }
    selected.value = r;
    if (index.value === 6) {
      await history();
      if (selected.value)
        interval = setInterval(() => history().catch((e) => (error.value = e.message)), 6000);
    }
  });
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
      <template v-else
        ><label
          >管理员手机号<input required pattern="1[0-9]{10}" v-model="phone" autocomplete="username"
        /></label>
        <label
          >登录密码<input
            type="password"
            required
            v-model="password"
            autocomplete="current-password" /></label
      ></template>
      <button class="solid" :disabled="busy">
        {{ busy ? '登录中…' : demo ? '进入演示后台' : '登录' }}
      </button>
      <p class="error">{{ error }}</p>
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
          ><em>{{ demo ? '本地演示' : '网关模式' }}</em>
        </div>
        <div class="line">
          <a v-if="demo" href="/preview" target="_blank" rel="noopener" class="preview"
            ><Smartphone />打开租客端</a
          >
          {{ user.nickName || user.userName }}
          <button @click="logout"><LogOut /> 退出</button>
        </div>
      </header>
      <AiCenter v-if="index === 9" />
      <section v-else>
        <div class="line">
          <h2>
            {{
              [
                '预约记录',
                '房源列表',
                '租客列表',
                '订单列表',
                '账单明细',
                '工单列表',
                '咨询会话',
                '参数列表',
                '运营概览',
              ][index]
            }}
          </h2>
          <div>
            <button @click="load(page)"><RefreshCw /> 刷新</button
            ><button
              v-if="index === 1"
              class="solid"
              @click="editor = { landlordId: user.userId, landlordName: user.nickName }"
            >
              <Plus /> 新增房源
            </button>
          </div>
        </div>
        <p v-if="error" class="error">{{ error }}</p>
        <div class="metrics" v-if="index === 8">
          <button
            v-for="s in summary"
            :key="s.index"
            @click="switchTo(s.index).then(() => (status = s.key))"
          >
            <component :is="menu[s.index][1]" />
            <div>
              {{ s.title }}<strong>{{ s.value }}</strong>
            </div>
          </button>
        </div>
        <template v-else>
          <div class="metrics" v-if="index === 0">
            <button
              v-for="(v, i) in current[3]"
              :key="v"
              @click="
                status = v;
                page = 1;
              "
            >
              <component :is="[Clock, CalendarDays, Check, X][i]" />
              <div>
                {{ caption(v) }}<strong>{{ rows.filter((r) => r.status === v).length }}</strong>
              </div>
            </button>
          </div>
          <div class="panel">
            <div class="line">
              <nav>
                <button
                  v-for="v in ['', ...current[3]]"
                  :key="v"
                  :class="{ on: v === status }"
                  @click="
                    status = v;
                    load();
                  "
                >
                  {{ v ? caption(v) : '全部' }}
                </button>
              </nav>
              <form @submit.prevent="load()" class="search">
                <Search /><input
                  type="search"
                  v-model="kw"
                  :placeholder="
                    {
                      0: '搜索房源、姓名或手机号',
                      1: '搜索房源',
                      2: '昵称或完整手机号',
                      7: '参数名',
                    }[index] || '搜索列表'
                  "
                  @input="page = 1"
                /><button class="solid">查询</button>
              </form>
            </div>
            <table>
              <thead>
                <tr>
                  <th v-for="(v, k) in current[4]" :key="k">{{ v }}</th>
                  <th v-if="current[3].length">状态</th>
                  <th>操作</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="r in shown" :key="r.id || r.userId">
                  <td v-for="(v, k) in current[4]" :key="k">
                    <img v-if="k === 'title' && r.coverImage" :src="r.coverImage" />{{
                      k === 'rentType'
                        ? dict.rentType[r[k]]
                        : k === 'type'
                          ? labels[r[k]]
                          : k === 'userPhone' || k === 'phoneNumber'
                            ? r[k]?.replace(/^(\d{3})\d{4}/, '$1****')
                            : (r[k] ?? '—')
                    }}
                  </td>
                  <td v-if="current[3].length">
                    <em :class="r.status">{{ caption(r.status) }}</em>
                  </td>
                  <td>
                    <button @click="open(r)">
                      {{ index === 1 ? '编辑' : index === 6 ? '回复' : '详情' }}
                    </button>
                    <button
                      v-if="index === 0 && ['PENDING', 'CONFIRMED'].includes(r.status)"
                      class="outline"
                      @click="update(r, r.status === 'PENDING' ? 'CONFIRMED' : 'COMPLETED')"
                    >
                      {{ r.status === 'PENDING' ? '确认预约' : '完成看房' }}
                    </button>
                    <button
                      v-if="index === 1 && r.status !== 'RENTING'"
                      @click="update(r, r.status === 'UP' ? 'DOWN' : 'UP')"
                    >
                      {{ r.status === 'UP' ? '下架' : '上架' }}
                    </button>
                  </td>
                </tr>
              </tbody>
            </table>
            <p v-if="!shown.length && !loading" class="empty">暂无匹配记录</p>
            <div class="line pager">
              共 {{ remote ? count : filtered.length }} 条记录
              <div>
                <button :disabled="page <= 1" @click="load(page - 1)">上一页</button>{{ page }} /
                {{ pages }}<button :disabled="page >= pages" @click="load(page + 1)">下一页</button>
              </div>
            </div>
          </div>
        </template>
        <p v-if="loading">正在加载…</p>
      </section>
    </main>
    <div class="overlay" v-if="selected || editor" @click.self="close">
      <div class="drawer">
        <button class="close" aria-label="关闭" @click="close"><X /></button>
        <Editor
          v-if="editor"
          :house="editor"
          @saved="
            close();
            load(page);
          "
        />
        <template v-if="selected"
          ><h2>{{ current[0] }}详情</h2>
          <template v-for="(v, k) in { ...current[4], ...info }" :key="k"
            ><p class="property" v-if="selected[k] != null && selected[k] !== ''">
              <span>{{ v }}</span
              >{{ ['type', 'status'].includes(k) ? caption(selected[k]) : selected[k] }}
            </p></template
          >
          <div v-if="index === 0 && ['PENDING', 'CONFIRMED'].includes(selected.status)">
            <button @click="update(selected, 'CANCELLED')">取消预约</button
            ><button
              class="solid"
              @click="update(selected, selected.status === 'PENDING' ? 'CONFIRMED' : 'COMPLETED')"
            >
              {{ selected.status === 'PENDING' ? '确认预约' : '完成看房' }}
            </button>
          </div>
          <div v-if="index === 5">
            <textarea v-model="note" placeholder="处理意见" /><button
              v-for="s in ['PROCESSING', 'RESOLVED', 'REJECTED']"
              :key="s"
              @click="update(selected, s)"
            >
              {{ caption(s) }}
            </button>
          </div>
          <AiProfile v-if="index === 2 || index === 6" :user-id="selected.userId" />
          <template v-if="index === 6"
            ><p v-for="m in chat" :key="m.id">
              <b>{{ m.senderName }}　</b>{{ m.content }}
            </p>
            <form class="line" @submit.prevent="send">
              <input v-model="text" placeholder="输入回复" required /><button
                class="solid"
                :disabled="busy"
              >
                发送
              </button>
            </form></template
          >
          <p v-if="error" class="error">{{ error }}</p></template
        >
      </div>
    </div>
  </div>
</template>
