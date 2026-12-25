<script setup>
import { computed, ref, onUnmounted, watch } from 'vue'
import { api, task, auth, tab, go, toast } from '../api'
import { formatTime } from '../shared'
import HomeCard from './HomeCard.vue'
const props = defineProps({ reply: Object, pending: Boolean, streaming: Boolean })
const emit = defineEmits(['ask', 'expanded'])
function compare() {
  const [a, b] = cards.value.house_cards
  emit('ask', '对比房源 #' + a.id + ' 和 #' + b.id)
}
function book() {
  emit('ask', '帮我约明天下午3点看房源 #' + cards.value.house_cards[0].id)
}
const expanded = ref(false)
const highlighted = ref('')
function showSources(cite = '') {
  highlighted.value = cite
  expanded.value = true
  emit('expanded')
}
const cards = computed(() => props.reply.cards)
const action = computed(() => cards.value.action_confirm)
const lines = computed(() =>
  props.reply.content.split('\n').map((line) => {
    const tone = /🔴|高风险/.test(line)
      ? 'red'
      : /🟡|需留心|中风险/.test(line)
        ? 'yellow'
        : /🟢|常规合理|低风险/.test(line)
          ? 'green'
          : ''
    const heading = /^\s*###\s+/.test(line)
    const body = line
      .replace(/^\s*###\s+/, '')
      .replace(/[🔴🟡🟢]/gu, '')
      .trim()
    const list = body.match(/^([-*+]|\d+[.)、])\s+/)
    const marker = list ? (list[1].length === 1 ? '•' : list[1]) : ''
    const parts = body.slice(list?.[0].length || 0).split(/(\*\*|\[\d+\])/g)
    let bold = false
    const tokens = []
    for (const part of parts) {
      if (part === '**') bold = !bold
      else if (part)
        tokens.push({ kind: /^\[\d+\]$/.test(part) ? 'cite' : bold ? 'strong' : '', text: part })
    }
    return { tone, heading, marker, parts: tokens }
  }),
)
const fields = [
  ['月租（元）', 'price'],
  ['面积（㎡）', 'area'],
  ['元/㎡/月', 'unitPrice'],
  ['租房类型', 'rentTypeText'],
  ['楼层', 'level'],
  ['朝向', 'positionText'],
  ['差异配套', 'diff'],
]
const group = computed(
  () =>
    cards.value.comparison_card?.map((h) => ({
      ...h,
      level: (h.floor ?? '—') + '/' + (h.totalFloor ?? '—'),
      diff: h.differentDevices?.join('、') || '—',
    })) || [],
)
// 缺失值与全组同价时不标记优势，允许并列最低。
const best = computed(() => {
  const result = {}
  for (const key of ['price', 'unitPrice']) {
    const values = group.value
      .map((h) => h[key])
      .filter((n) => n != null && n !== '' && Number.isFinite(Number(n)))
      .map(Number)
    if (new Set(values).size > 1) result[key] = Math.min(...values)
  }
  return result
})
function isBest(h, key) {
  return (
    best.value[key] != null && h[key] != null && h[key] !== '' && Number(h[key]) === best.value[key]
  )
}
const left = ref(0)
let timer
function tick() {
  const a = action.value
  if (!a || a.status !== 'WAIT_CONFIRM') {
    clearInterval(timer)
    return
  }
  left.value = Math.max(0, Math.ceil((a.expiresAt - Date.now()) / 1000))
  if (!left.value) {
    a.status = 'EXPIRED'
    clearInterval(timer)
  }
}

watch(
  action,
  (a) => {
    clearInterval(timer)
    if (
      a?.status === 'WAIT_CONFIRM' &&
      uni.getStorageSync('aiIgnored')?.[props.reply.traceId] === a.expiresAt
    )
      a.status = 'CANCELLED'
    if (a?.status === 'WAIT_CONFIRM') {
      timer = setInterval(tick, 1000)
      tick()
    }
  },
  { immediate: true },
)
onUnmounted(() => clearInterval(timer))
const countdown = computed(
  () => Math.floor(left.value / 60) + ':' + String(left.value % 60).padStart(2, '0'),
)
function cancel() {
  const a = action.value
  a.status = 'CANCELLED'
  // 仅记录本机放弃的消息编号，不保存凭据和联系方式。
  const ignored = uni.getStorageSync('aiIgnored') || {}
  for (const key in ignored) if (ignored[key] <= Date.now()) delete ignored[key]
  ignored[props.reply.traceId] = a.expiresAt
  uni.setStorageSync('aiIgnored', ignored)
}
const { busy, run: submit } = task(async () => {
  tick()
  const a = action.value
  if (a.status !== 'WAIT_CONFIRM' || !auth()) return
  const { confirmToken, userPhone, remark } = a
  if (!/^1\d{10}$/.test(userPhone)) return toast('请核对手机号')
  try {
    Object.assign(a, await api('/ai/agent/confirm-action', { confirmToken, userPhone, remark }))
    delete a.confirmToken
  } catch (e) {
    a.status = 'UNKNOWN'
    throw e
  }
})
</script>
<template>
  <view class="answer">
    <view class="row by"
      ><image class="star" src="/static/advisor.svg" />栖间 AI
      <text v-if="streaming" class="working">正在生成</text></view
    >
    <view v-if="reply.step" class="badge step">{{ reply.step }}</view>
    <view
      v-for="(line, i) in lines"
      :key="i"
      class="paragraph break"
      :class="[line.tone, { heading: line.heading, indented: !!line.marker }]"
      ><text v-if="line.marker" class="marker">{{ line.marker }}</text>
      <template v-for="(part, j) in line.parts" :key="j">
        <text v-if="part.kind === 'cite'" class="cite" @tap="showSources(part.text)">{{ part.text }}</text>
        <text v-else :class="part.kind">{{ part.text }}</text>
      </template>
    </view>
    <view v-if="streaming" class="cursor" />
    <view v-if="reply.stopped" class="sub">已停止生成</view>
    <view v-if="reply.error" class="red">{{ reply.error }}</view>
    <view v-if="reply.login" class="link" @tap="go('login')">登录租客账号 ›</view>
    <view v-if="cards.house_cards">
      <view v-if="!cards.house_cards.length" class="sub"
        >未匹配到上架房源，试试调整预算或区域。</view
      >
      <HomeCard v-for="h in cards.house_cards" :key="h.id" :item="h" />
      <view v-if="cards.house_cards.length && !pending" class="chips">
        <text class="chip active" v-if="cards.house_cards.length > 1" @tap="compare()"
          >对比前两套</text
        >
        <text class="chip active" @tap="book()">明天下午 3 点看第一套</text>
      </view>
    </view>
    <scroll-view scroll-x v-if="group.length" class="compare">
      <view class="columns" :style="{ width: 144 + 237 * group.length + 'rpx' }">
        <view class="cells header"
          ><view class="labels">房源</view>
          <view class="value cut" v-for="h in group" :key="h.id" @tap="go('detail?id=' + h.id)"
            >{{ h.communityName || h.title }} ›</view
          >
        </view>
        <view v-for="f in fields" :key="f[1]" class="cells">
          <view class="labels">{{ f[0] }}</view>
          <view
            v-for="h in group"
            :key="h.id"
            class="value break"
            :class="{
              money: f[1] === 'price' || f[1] === 'unitPrice',
              deal: isBest(h, f[1]),
              equipment: f[1] === 'diff' && h.diff !== '—',
            }"
            @tap="go('detail?id=' + h.id)"
          >
            {{ h[f[1]] ?? '—' }}<text v-if="isBest(h, f[1])" class="better">更优</text>
          </view>
        </view>
      </view>
    </scroll-view>
    <view v-if="action" class="draft">
      <view class="line receipt"
        >预约看房
        <text v-if="action.status === 'WAIT_CONFIRM'" class="badge PENDING"
          >待确认 {{ countdown }}</text
        ><text v-if="action.status === 'SUBMITTED'" class="badge">✓ 预约已提交</text></view
      >
      <view class="subject">{{ action.houseTitle }}</view>
      <view class="when">{{ formatTime(action.appointTime) }} · {{ action.userName }}</view>
      <template v-if="action.status === 'WAIT_CONFIRM'">
        <view class="field"
          >手机<input class="draft-input" type="number" v-model="action.userPhone" maxlength="11" :disabled="busy"
        /></view>
        <view class="field"
          >备注<input class="draft-input" v-model="action.remark" maxlength="255" placeholder="选填" :disabled="busy"
        /></view>
        <view class="end"
          ><button class="draft-button" :disabled="busy" @tap="cancel()">取消</button
          ><button :disabled="busy || pending" class="draft-button primary" @tap="submit()">
            {{ busy ? '提交中…' : '确认预约' }}
          </button></view
        >
      </template>
      <view
        v-else-if="action.status === 'SUBMITTED' || action.status === 'UNKNOWN'"
        class="proof"
        @tap="tab('visits')"
      >
        {{
          action.status === 'SUBMITTED'
            ? '待管家确认 · 预约单 #' + action.appointmentId
            : '提交结果未确认，请先核对记录'
        }}
        · 我的预约 ›
      </view>
      <view v-else class="sub"
        >{{ action.status === 'CANCELLED' ? '本次已取消' : '确认已过期' }}，可重新发起预约。</view
      >
    </view>
    <view v-if="cards.citations?.length" class="sources">
      <view class="line link" @tap="expanded ? (expanded = false) : showSources()"
        ><view class="source-title"
          >参考规则出处 <text class="count">{{ cards.citations.length }}</text></view
        ><text>{{ expanded ? '收起 −' : '展开 +' }}</text></view
      >
      <view v-if="expanded">
        <view
          class="excerpt break"
          :class="{ highlighted: highlighted === '[' + c.index + ']' }"
          v-for="c in cards.citations"
          :key="c.index"
        >
          <view class="strong">[{{ c.index }}] {{ c.docTitle }}</view>
          <view class="sub">{{ (c.sectionPath || '').split('>').join('›') }}</view>
          <view class="snippet">{{ c.snippet }}</view>
          <view class="score"
            >重排匹配分 {{ c.rerankScore == null ? '—' : Number(c.rerankScore).toFixed(4) }}</view
          >
        </view>
      </view>
    </view>
  </view>
</template>
<style scoped>
.answer {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  padding: 23rpx;
  border-radius: var(--radius-lg);
  line-height: 1.72;
  box-shadow: 0 6rpx 22rpx #193a3108;
}
.by {
  font-weight: bold;
  color: var(--color-text-secondary);
  margin-bottom: 14rpx;
  font-size: 26rpx;
  gap: 12rpx;
}
.star {
  width: 50rpx;
  height: 50rpx;
}
.cursor {
  height: 12rpx;
  width: 12rpx;
  background: var(--g);
  border-radius: 50%;
  box-shadow: 0 0 0 7rpx #19ad9322;
  margin: 15rpx 6rpx;
}
.working {
  font-size: 22rpx;
  font-weight: 400;
  margin-left: auto;
}
.working,
.cursor,
.step {
  animation: pulse 0.8s infinite alternate;
}
@keyframes pulse {
  to {
    opacity: 0.43;
  }
}
.paragraph {
  min-height: 14rpx;
  word-break: normal;
  position: relative;
}
.heading {
  font-size: 32rpx;
  font-weight: bold;
  margin: 20rpx 0 10rpx;
  color: var(--color-text-secondary);
}
.paragraph.indented {
  padding-left: 60rpx;
}
.marker {
  position: absolute;
  left: 10rpx;
  width: 42rpx;
  text-align: center;
  color: var(--g);
  font-weight: bold;
}
.cite,
.count,
.score {
  font-size: 21rpx;
  color: var(--color-text-secondary);
  background: var(--color-surface-muted);
  display: inline-block;
  line-height: 1.5;
  padding: 1rpx 10rpx;
  border-radius: 50rpx;
}
.cite {
  display: inline-flex;
  min-width: 32px;
  min-height: 32px;
  align-items: center;
  justify-content: center;
  vertical-align: middle;
  color: var(--color-primary);
  margin: 0 5rpx;
  font-weight: 600;
}
.strong,
.subject,
.source-title {
  font-weight: bold;
}
.paragraph .strong {
  background: linear-gradient(transparent 65%, #b2ebd9 65%);
}
.red,
.yellow,
.green {
  margin: 14rpx 0;
  padding: 18rpx 20rpx;
  border-radius: 12rpx 22rpx 22rpx 12rpx;
  border-left: 6rpx solid;
}
.red {
  background: #fff0ea;
  color: #a53d27;
  border-color: #e0683b;
}
.yellow {
  background: #fff6de;
  color: #825415;
  border-color: #efb13f;
}
.green {
  background: #e8f7ef;
  color: var(--color-text-secondary);
  border-color: #19ad93;
}
.red .strong,
.yellow .strong,
.green .strong {
  background: none;
  margin-right: 6rpx;
}
.sources,
.draft,
.compare {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  padding: 16rpx;
  margin-top: 18rpx;
  border-radius: var(--radius-lg);
  font-size: 26rpx;
  overflow-wrap: anywhere;
}
.chips {
  margin: 24rpx 0 0;
}
.chip {
  font-size: 23rpx;
  border: 1px solid #c2e7dc;
  padding: 11rpx 20rpx;
  background: #f2fbf6;
}
.chip:active {
  background: #def6ee;
}
.compare {
  padding: 0;
  overflow: hidden;
  box-sizing: border-box;
}
.columns {
  min-width: 100%;
  font-size: 24rpx;
}
.cells {
  display: flex;
  text-align: center;
  border-bottom: 1px solid #edf3ef;
}
.labels,
.value {
  padding: 17rpx 5rpx;
}
.labels {
  position: sticky;
  left: 0;
  z-index: 1;
  width: 144rpx;
  flex: none;
  color: var(--color-text-secondary);
  background: var(--color-surface-muted);
  border-right: 1px solid var(--color-border);
}
.value {
  min-height: 34px;
  flex: 1;
  min-width: 0;
}
.header,
.header .labels {
  background: var(--color-neutral-bg);
  color: var(--color-text-secondary);
  font-weight: bold;
}
.money {
  color: var(--color-price);
}
.deal {
  font-weight: bold;
  background: #fff8ef;
}
.better {
  font-size: 19rpx;
  padding: 3rpx 7rpx;
  background: #ffe3cf;
  border-radius: 22rpx;
  margin-left: 5rpx;
}
.equipment {
  color: var(--color-primary);
  font-weight: bold;
}
.draft {
  padding: 0 var(--space-3) var(--space-3);
  border-color: var(--color-border);
  overflow: hidden;
}
.receipt {
  background: var(--color-surface-muted);
  margin: 0 calc(-1 * var(--space-3));
  padding: var(--space-2) var(--space-3);
  font-weight: bold;
  font-size: 30rpx;
  color: var(--color-text-secondary);
}
.receipt .badge {
  padding: 6rpx 16rpx;
  font-variant-numeric: tabular-nums;
}
.subject {
  margin-top: 22rpx;
  font-size: 28rpx;
}
.when {
  color: var(--color-text-secondary);
  border-bottom: 1px dashed var(--color-border-strong);
  padding: 6rpx 0 20rpx;
  margin-bottom: 18rpx;
}
.field {
  border: none;
  padding: 9rpx 0;
  gap: 24rpx;
}
.field .draft-input {
  border: 1px solid var(--color-border-strong);
  border-radius: 16rpx;
  padding: 16rpx 20rpx;
  height: max(40px, 88rpx);
  text-align: left;
  font-size: 26rpx;
  min-width: 0;
}
.end .draft-button {
  min-height: 40px;
  border-radius: var(--radius-lg);
  flex: 1;
}
.end .primary {
  flex: 2;
}
.proof {
  background: var(--color-surface-muted);
  color: var(--color-text-secondary);
  border-radius: 16rpx;
  padding: 18rpx;
  font-weight: bold;
}
.sources {
  padding: 17rpx 21rpx;
  font-size: 24rpx;
}
.source-title {
  font-size: 26rpx;
  color: #28544d;
}
.excerpt {
  border-top: 1px solid #e6efeb;
  padding-top: 20rpx;
  margin-top: 18rpx;
}
.snippet {
  background: #f4f8f6;
  border-left: 5rpx solid #8dcdbd;
  padding: 12rpx 18rpx;
  color: #476760;
  border-radius: 6rpx 14rpx 14rpx 6rpx;
}
.score {
  margin-top: 12rpx;
  padding: 5rpx 14rpx;
}
.highlighted .snippet {
  border-color: var(--color-primary);
  background: var(--color-surface-muted);
}
.answer .chip, .answer .link, .proof {
  min-height: 34px;
  min-width: 32px;
  display: flex;
  align-items: center;
  box-sizing: border-box;
}
.receipt .badge:not(.PENDING) {
  color: var(--color-success-fg);
  background: var(--color-success-bg);
}
.proof { color: var(--color-primary); }
</style>
