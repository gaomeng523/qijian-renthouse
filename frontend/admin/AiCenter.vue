<script setup>
import { ref, computed, onMounted } from 'vue'
import {
  RefreshCw,
  Plus,
  Search,
  X,
  Database,
  Activity,
  BookOpen,
  ScanSearch,
} from 'lucide-vue-next'
import AiMonitor from './AiMonitor.vue'
import { api } from './api'
import { query } from '../src/shared'
const tabs = ['监控看板', '知识库与索引', 'RAG 召回调试']
const scenes = {
  CHAT_GUIDE: '找房导购',
  CONTRACT_RAG: '合同问答',
  PROFILE_EXTRACT: '画像抽取',
  RAG_DEBUG: '召回调试',
}
const codes = { SUCCESS: '成功', FALLBACK: '降级', ERROR: '失败' }
const categories = {
  RULE: '租务规则',
  DEPOSIT: '押金退租',
  REPAIR: '维修权责',
  BILL: '账单费用',
  CONTRACT: '合同风险',
}
const details = {
  traceId: '追踪号',
  sessionId: '会话编号',
  userId: '用户编号',
  scene: '调用场景',
  modelName: '模型',
  status: '状态',
  createTime: '调用时间',
  ttftMs: '首字耗时 ms',
  totalLatencyMs: '总耗时 ms',
  promptTokens: '输入 Tokens',
  completionTokens: '输出 Tokens',
  totalTokens: '合计 Tokens',
  estimatedCost: '预估费用 ¥',
  toolsCalled: '工具调用',
  ragHitCount: '召回切片数',
  errorMsg: '异常摘要',
}
function fieldValue(key, value) {
  if (value == null || value === '') return '—'
  if (key === 'estimatedCost') return Number(value).toFixed(6)
  if (key === 'scene') return scenes[value] || value
  if (key === 'status') return codes[value] || value
  return value
}
const groups = {
  链路与身份: ['traceId', 'sessionId', 'userId', 'scene', 'modelName', 'status', 'createTime'],
  '耗时与 Token 账单': [
    'ttftMs',
    'totalLatencyMs',
    'promptTokens',
    'completionTokens',
    'totalTokens',
    'estimatedCost',
  ],
  工具与检索状态: ['toolsCalled', 'ragHitCount', 'errorMsg'],
}
const examples = {
  提前退租违约金: '提前退租需要支付多少违约金，押金能退吗？',
  中介代签留痕: '中介代签租房合同，需要核对哪些授权材料并留痕？',
  空调自然老化维修: '空调自然老化导致故障，维修费用由谁承担？',
  中途换电表计费: '租期中途更换电表，新旧电表读数如何计费？',
}
const tab = ref(0),
  stats = ref(),
  index = ref(),
  result = ref(),
  selected = ref(),
  draft = ref(),
  rows = ref([]),
  page = ref(1),
  count = ref(0)
const filter = ref({ scene: '', status: '', userId: '', keyword: '' }),
  applied = ref({}),
  question = ref('住了一半不想租了，押金怎么退？'),
  topK = ref(4)
const busy = ref(false),
  error = ref(''),
  notice = ref('')
const syncRate = computed(() => {
  const { upCount, pointCount } = index.value
  if (pointCount == null || !upCount) return null
  return Math.round((pointCount / upCount) * 1000) / 10
})
const pages = computed(() => Math.max(1, Math.ceil(count.value / 10)))
const score = (n) => (n == null ? '—' : Number(n).toFixed(4))
const call = (path, data, method) => api('/ai/admin/' + path, data, method)
async function run(fn) {
  if (busy.value) return
  busy.value = true
  error.value = notice.value = ''
  try {
    await fn()
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}
async function load(n = 1) {
  if (tab.value === 2) return
  const monitor = tab.value === 0
  const [info, data] = await Promise.all([
    call(monitor ? 'monitor/overview' : 'house-index/status'),
    call(
      (monitor ? 'monitor/logs?' : 'knowledge/list?') +
        query({ pageNo: n, pageSize: 10, ...(monitor ? applied.value : {}) }),
    ),
  ])
  if (!data.list.length && n > 1) return load(n - 1)
  if (monitor) stats.value = info
  else index.value = info
  rows.value = data.list
  count.value = data.totals
  page.value = n
}
function change(i) {
  if (busy.value) return
  tab.value = i
  rows.value = []
  count.value = 0
  page.value = 1
  run(() => load())
}
function search() {
  applied.value = { ...filter.value }
  run(() => load())
}
function write(path, label, data = {}, method = 'POST') {
  if (method === 'DELETE' && !confirm('删除此文档及其切片？')) return
  if (path.includes('rebuild') && !confirm('确认重新同步全部上架房源？')) return
  run(async () => {
    const value = await call(path, method === 'DELETE' ? undefined : data, method)
    draft.value = null
    notice.value =
      label +
      (path.endsWith('rebuild')
        ? '，写入 ' + value + ' 套'
        : path.endsWith('init')
          ? '，新增 ' + value + ' 篇'
          : '')
    await load(page.value)
  })
}
function edit(row = {}) {
  const { id, title = '', markdownContent = '', category = 'RULE', status = 1 } = row
  draft.value = { id, title, markdownContent, category, status: Number(status) }
  error.value = notice.value = ''
}
function fillExample(value) {
  question.value = value
  result.value = null
}
function test() {
  run(async () => {
    result.value = null
    result.value = await call('knowledge/debug-retrieve', {
      query: question.value.trim(),
      topK: topK.value,
    })
  })
}
onMounted(() => change(0))
</script>
<template>
  <section class="center">
    <div class="line toolbar">
      <nav>
        <button
          v-for="(t, i) in tabs"
          :key="t"
          :class="{ on: i === tab }"
          :disabled="busy"
          @click="change(i)"
        >
          <component :is="[Activity, BookOpen, ScanSearch][i]" />{{ t }}
        </button>
      </nav>
      <button v-if="tab !== 2" :disabled="busy" @click="run(() => load(page))">
        <RefreshCw />刷新
      </button>
    </div>
    <p v-if="busy">正在处理…</p>
    <p v-if="error && !draft" class="error">{{ error }}</p>
    <p v-if="notice" class="success">{{ notice }}</p>
    <AiMonitor v-if="!tab && stats" :stats="stats" :scenes="scenes" />
    <div class="panel index line" v-if="tab === 1 && index">
      <div>
        <Database /><b>房源向量索引</b>　<em class="light" :class="{ DOWN: !index.qdrantOnline }"
          >Qdrant {{ index.qdrantOnline ? '在线' : '离线' }}</em
        >
        <p>最近同步　{{ index.lastSyncTime || '暂无' }}</p>
      </div>
      <div>
        上架房源<strong>{{ index.upCount }}</strong>
      </div>
      <div>
        向量点数<strong>{{ index.pointCount }}</strong>
      </div>
      <div class="sync">
        <div class="line">
          点数 / 上架房源<b>{{ syncRate == null ? '—' : syncRate + '%' }}</b>
        </div>
        <div class="meter"><div :style="{ width: Math.min(100, syncRate || 0) + '%' }" /></div>
        <small v-if="index.pointCount !== index.upCount">数量不一致，请核对索引</small>
      </div>
      <button class="outline" :disabled="busy" @click="write('house-index/rebuild', '重建完成')">
        <RefreshCw />一键全量重建房源向量
      </button>
    </div>
    <div class="panel" v-if="tab !== 2">
      <template v-if="tab === 0">
        <div class="line">
          <b>调用流水</b>
          <form class="filters" @submit.prevent="search">
            <select aria-label="场景" v-model="filter.scene">
              <option value="">全部场景</option>
              <option v-for="(v, k) in scenes" :key="k" :value="k">{{ v }}</option>
            </select>
            <select aria-label="状态" v-model="filter.status">
              <option value="">全部状态</option>
              <option v-for="(v, k) in codes" :key="k" :value="k">{{ v }}</option>
            </select>
            <input placeholder="用户 ID" pattern="[0-9]+" v-model.trim="filter.userId" />
            <input placeholder="追踪号、工具或模型" maxlength="100" v-model="filter.keyword" />
            <button class="solid" :disabled="busy"><Search />查询</button>
          </form>
        </div>
        <table>
          <thead>
            <tr>
              <th>调用时间</th>
              <th>用户 ID</th>
              <th>场景</th>
              <th>首字 / 总耗时 ms</th>
              <th>Tokens</th>
              <th>工具</th>
              <th>命中</th>
              <th>状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="r in rows" :key="r.id" @click="selected = r">
              <td>{{ r.createTime }}</td>
              <td>{{ r.userId || '访客' }}</td>
              <td>{{ scenes[r.scene] }}</td>
              <td>{{ r.ttftMs ?? '—' }} / {{ r.totalLatencyMs }}</td>
              <td>{{ r.totalTokens }}</td>
              <td>{{ r.toolsCalled || '—' }}</td>
              <td>{{ r.ragHitCount }}</td>
              <td>
                <em :class="r.status">{{ codes[r.status] }}</em>
              </td>
              <td><button>详情</button></td>
            </tr>
          </tbody>
        </table>
      </template>
      <template v-else>
        <div class="line">
          <b>租务知识库</b>
          <div>
            <button :disabled="busy" @click="write('knowledge/init', '初始化完成')">
              一键初始化默认知识库</button
            ><button class="solid" @click="edit()" :disabled="busy"><Plus />新增文档</button>
          </div>
        </div>
        <table>
          <thead>
            <tr>
              <th>标题</th>
              <th>分类</th>
              <th>切片数</th>
              <th>状态</th>
              <th>更新时间</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="r in rows" :key="r.id">
              <td>{{ r.title }}</td>
              <td>{{ categories[r.category] }}</td>
              <td>{{ r.chunkCount }}</td>
              <td>
                <em :class="{ DOWN: !Number(r.status) }">{{
                  Number(r.status) ? '启用' : '停用'
                }}</em>
              </td>
              <td>{{ r.updateTime }}</td>
              <td>
                <button @click="edit(r)" :disabled="busy">编辑</button
                ><button
                  class="error"
                  :disabled="busy"
                  @click="write('knowledge/' + r.id, '文档已删除', undefined, 'DELETE')"
                >
                  删除
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </template>
      <div class="empty" v-if="!rows.length && !busy">暂无记录</div>
      <div class="line pager">
        共 {{ count }} 条记录
        <div>
          <button :disabled="busy || page <= 1" @click="run(() => load(page - 1))">上一页</button
          >{{ page }} / {{ pages
          }}<button :disabled="busy || page >= pages" @click="run(() => load(page + 1))">
            下一页
          </button>
        </div>
      </div>
    </div>
    <template v-else>
      <div class="panel tester">
        <form class="line" @submit.prevent="test">
          <label class="grow"
            >测试问题<input
              required
              maxlength="512"
              v-model="question"
              :disabled="busy"
              @input="result = null"
              placeholder="输入租务问题"
          /></label>
          <label
            >Top-K<input
              type="number"
              required
              min="1"
              max="20"
              v-model.number="topK"
              :disabled="busy"
              @input="result = null"
          /></label>
          <button class="solid" :disabled="busy || !question.trim()"><Search />测试检索</button>
        </form>
        <div class="examples">
          <small>试试这些问题</small
          ><button
            v-for="(value, label) in examples"
            :key="label"
            :disabled="busy"
            @click="fillExample(value)"
          >
            {{ label }}
          </button>
        </div>
      </div>
      <div class="panel matches" v-if="result">
        <div class="line">
          <b>命中 {{ result.hits.length }} / {{ result.candidateCount }} 个候选切片</b>
          <div>
            检索总耗时 <b>{{ result.elapsedMs }} ms</b
            ><template v-if="result.rerankElapsedMs != null"
              >　重排 <b>{{ result.rerankElapsedMs }} ms</b></template
            >　<em :class="{ DOWN: !result.denseAvailable }"
              >稠密向量{{ result.denseAvailable ? '启用' : '未启用' }}</em
            >　<em :class="{ DOWN: !result.reranked }">{{
              result.reranked ? '已完成 Rerank' : '未重排'
            }}</em>
          </div>
        </div>
        <table>
          <thead>
            <tr>
              <th>最终名次</th>
              <th>文档与切片</th>
              <th>向量得分 / 名次</th>
              <th>关键词 / 名次</th>
              <th>RRF / 名次</th>
              <th>Rerank 得分</th>
              <th>变化</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="h in result.hits" :key="h.chunkId">
              <td>
                <b>#{{ h.finalRank }}</b>
              </td>
              <td class="chunk">
                <b>{{ h.docTitle }}</b>
                <p>{{ h.sectionPath }}</p>
                {{ h.content }}
              </td>
              <td>{{ score(h.vectorScore) }} / {{ h.vectorRank ?? '—' }}</td>
              <td>{{ score(h.keywordScore) }} / {{ h.keywordRank ?? '—' }}</td>
              <td>{{ score(h.rrfScore) }} / {{ h.rrfRank ?? '—' }}</td>
              <td class="success">
                <b>{{ score(h.rerankScore) }}</b>
                <div v-if="h.rerankScore != null" class="meter">
                  <div :style="{ width: Math.max(0, Math.min(100, h.rerankScore * 100)) + '%' }" />
                </div>
              </td>
              <td>
                <em v-if="h.rankChange" class="rank" :class="{ ERROR: h.rankChange < 0 }"
                  >{{ h.rankChange > 0 ? '↑ +' : '↓ ' }}{{ h.rankChange }}</em
                ><small v-else>持平</small>
              </td>
            </tr>
          </tbody>
        </table>
        <div class="empty" v-if="!result.hits.length">未召回切片，请检查知识库与文档状态</div>
      </div>
    </template>
    <div class="overlay" v-if="selected || draft" @click.self="!busy && (draft = selected = null)">
      <div class="drawer">
        <button class="close" aria-label="关闭" :disabled="busy" @click="draft = selected = null">
          <X />
        </button>
        <template v-if="selected"
          ><h2>调用详情</h2>
          <div class="trace" v-for="(fields, name) in groups" :key="name">
            <b>{{ name }}</b>
            <p class="property" v-for="k in fields" :key="k">
              <span>{{ details[k] }}</span
              >{{ fieldValue(k, selected[k]) }}
            </p>
          </div></template
        >
        <form v-if="draft" @submit.prevent="write('knowledge/save', '文档已保存并重新切片', draft)">
          <h2>{{ draft.id ? '编辑' : '新增' }}文档</h2>
          <label>标题<input v-model.trim="draft.title" required maxlength="120" /></label>
          <div class="fields">
            <label
              >分类<select v-model="draft.category">
                <option v-for="(v, k) in categories" :key="k" :value="k">{{ v }}</option>
              </select></label
            >
            <label
              >状态<select v-model="draft.status">
                <option :value="1">启用</option>
                <option :value="0">停用</option>
              </select></label
            >
          </div>
          <label
            >Markdown 正文<textarea
              v-model="draft.markdownContent"
              required
              rows="18"
              placeholder="## 章节标题"
            />
          </label>
          <p v-if="error" class="error">{{ error }}</p>
          <button class="solid" :disabled="busy || !draft.markdownContent.trim()">
            保存并重新切片
          </button>
        </form>
      </div>
    </div>
  </section>
</template>
<style scoped>
.center {
  color: #192f2d;
}
.panel {
  margin-bottom: 18px;
}
.index {
  background: linear-gradient(110deg, #fffefa, #e6f6ef);
  padding: 24px;
}
.index p,
.chunk p {
  color: #71827e;
  margin: 6px 0;
}
.index strong {
  display: block;
  font-size: 24px;
}
.filters {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}
.filters input,
.filters select {
  border: 1px solid #d9e3df;
  width: 120px;
  padding: 7px 10px;
  margin: 0;
}
.filters input:last-of-type {
  width: 182px;
}
.success,
.chunk p {
  color: var(--g);
}
.FALLBACK {
  background: #fff3df;
  color: #995809;
}
.ERROR {
  background: #fff0ea;
  color: #b14925;
}
.grow {
  flex: 1;
}
.grow + label {
  width: 110px;
}
.tester .solid {
  margin-top: 25px;
}
.chunk {
  width: 40%;
  max-width: 440px;
  white-space: pre-line;
}
.matches em:before {
  display: none;
}
.drawer p {
  margin: 4px 0;
}
.overlay {
  z-index: 3;
}

.toolbar {
  margin: 14px 0 18px;
}
.toolbar nav {
  display: flex;
  gap: 4px;
  background: #e4eeea;
  border-radius: 50px;
  padding: 5px;
}
.toolbar nav button {
  border: 0;
  border-radius: 40px;
  padding: 9px 22px;
  color: #536961;
}
.toolbar nav .on {
  background: white;
  color: #007763;
  box-shadow: 0 2px 8px #1553411a;
}
.sync {
  width: 22%;
  font-size: 13px;
}
.meter {
  height: 7px;
  border-radius: 20px;
  background: #deebe6;
  overflow: hidden;
  margin-top: 7px;
}
.meter div {
  height: 100%;
  border-radius: 20px;
  background: linear-gradient(90deg, #40cfac, #008572);
}
.light:before {
  content: '';
  display: inline-block;
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: currentColor;
}
.light:not(.DOWN):before {
  animation: ping 2s infinite;
}
@keyframes ping {
  from {
    box-shadow: 0 0 0 0 #19ad9366;
  }
  to {
    box-shadow: 0 0 0 6px transparent;
  }
}
.examples {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 6px;
}
.examples button {
  background: #eff8f4;
  border: 1px solid #d4ece3;
  border-radius: 30px;
  font-size: 13px;
  padding: 6px 13px;
}
.examples button:hover {
  background: #def4ed;
}
.matches td {
  padding: 19px 12px;
}
.matches .rank {
  font-weight: 700;
  font-size: 13px;
}
.matches td:first-child b {
  color: #008572;
  font-size: 16px;
}
.matches .line {
  margin-bottom: 24px;
}
.trace {
  padding: 18px;
  border: 1px solid #e5eeeb;
  background: white;
  border-radius: 16px;
  margin-bottom: 16px;
}
.trace b {
  color: #066858;
}
.trace .property {
  margin: 0;
  font-size: 13px;
  padding: 9px 0;
}
.trace .property:last-child {
  border: none;
}
</style>
