<script setup>
import { ref, computed, nextTick } from 'vue'
import { onLoad, onShow, onHide, onUnload } from '@dcloudio/uni-app'
import { me, auth, api, go, ask, task, toast } from '../api'
import { requestStream } from '../ai-stream'
import { formatTime } from '../shared'
import AiReply from '../components/AiReply.vue'
const scene = ref('GUIDE'),
  context = ref(),
  session = ref(),
  rows = ref([]),
  input = ref(''),
  owner = ref(me().userId)
const busy = ref(false),
  panel = ref(''),
  sessions = ref([]),
  contract = ref(''),
  scroll = ref(0)
const focused = ref(false)
const contextTitle = computed(() => {
  for (const row of rows.value) {
    const house = row.cards?.house_cards?.find((h) => String(h.id) === String(context.value))
    if (house) return house.communityName || house.title
  }
  return '房源 #' + context.value
})
const guide = computed(() => scene.value === 'GUIDE')
const prompts = computed(() =>
  guide.value
    ? ['帮我找 4500 元内的整租房', '想要近地铁、采光好的房子', '适合做饭的两居室']
    : ['提前退租时押金怎么退？', '空调自然损坏谁来维修？', '水电费应当怎么结算？'],
)
const cache = {}
let channel, waiting
function bottom() {
  nextTick(() => (scroll.value += 100000))
}
function reset(mode = scene.value) {
  if (busy.value) return
  scene.value = mode
  rows.value = []
  context.value = session.value = undefined
  input.value = panel.value = contract.value = ''
  delete cache[mode]
}
function switchScene(mode) {
  if (busy.value || mode === scene.value) return
  cache[scene.value] = { rows: rows.value, session: session.value, context: context.value }
  scene.value = mode
  rows.value = cache[mode]?.rows || []
  session.value = cache[mode]?.session
  context.value = cache[mode]?.context
  input.value = ''
  bottom()
}
function clearContext() {
  stop()
  reset()
}
function stop() {
  if (!channel) return
  channel.abort()
  channel = null
  busy.value = false
  const last = rows.value[rows.value.length - 1]
  if (last) {
    last.step = ''
    last.stopped = true
  }
}
async function send(value, review = false) {
  const message = value.trim()
  if (!message || busy.value) return
  if ((review || /预约|约.*看|我的.*(租约|账单)/.test(message)) && !me().userId) {
    waiting = { message, review }
    go('login')
    return
  }
  const body = review
    ? { sessionId: session.value, contractText: contract.value.trim() || undefined }
    : { message, scene: scene.value, sessionId: session.value, contextHouseId: context.value }
  input.value = panel.value = ''
  busy.value = true
  rows.value.push(
    { role: 'USER', content: message },
    { role: 'ASSISTANT', content: '', cards: {}, step: '正在理解你的问题…' },
  )
  const answer = rows.value[rows.value.length - 1]
  bottom()
  let current
  try {
    current = channel = requestStream(
      review ? '/ai/contract/review/stream' : '/ai/nologin/chat/stream',
      body,
      (event, data) => {
        if (channel !== current) return
        if (event === 'meta') {
          session.value = data.sessionId || undefined
          answer.id = data.messageId
          answer.traceId = data.traceId
        } else if (event === 'tool_status') answer.step = data.label
        else {
          answer.step = ''
          if (event === 'delta') answer.content += data.content
          if (event === 'error') answer.error = data.message
          if (event === 'done' && review) contract.value = ''
          if (['action_confirm', 'comparison_card', 'house_cards', 'citations'].includes(event))
            answer.cards[event] = data
          answer.login = !me().userId && /登录/.test(answer.content + (answer.error || ''))
        }
        bottom()
      },
    )
    await current.promise
  } catch (e) {
    if (channel === current) {
      answer.error = e.message || '请求失败'
      answer.login = /登录/.test(answer.error)
    }
  } finally {
    if (channel === current) {
      channel = null
      answer.step = ''
      busy.value = false
      bottom()
    }
  }
}
const { run: history, busy: loading } = task(async () => {
  if (busy.value || !auth()) return
  sessions.value = await api('/ai/session/list')
  panel.value = 'history'
})
const { run: open } = task(async (s) => {
  const data = await api('/ai/session/' + s.id + '/messages')
  switchScene(s.scene)
  rows.value = data.map((m) => {
    let cards = {}
    try {
      cards = JSON.parse(m.cardsJson) || {}
    } catch {}
    return { ...m, cards }
  })
  session.value = s.id
  context.value = s.contextHouseId || undefined
  panel.value = ''
  bottom()
})
const { run: remove } = task(async (s) => {
  if (!(await ask('删除这段对话及历史消息？'))) return
  await api('/ai/session/' + s.id, undefined, 'DELETE')
  sessions.value = sessions.value.filter((r) => r.id !== s.id)
  if (cache[s.scene]?.session === s.id) delete cache[s.scene]
  if (session.value === s.id) {
    reset()
    panel.value = 'history'
  }
})
const { run: handoff, busy: passing } = task(async () => {
  if (!auth()) return
  if (!session.value) return toast('请先发送找房需求，管家会收到对话摘要')
  const { chatSessionId } = await api('/ai/chat/handoff', {
    sessionId: session.value,
    houseId: context.value,
  })
  go('chat?id=' + chatSessionId)
})
onLoad((o) => {
  context.value = o.contextHouseId ? Number(o.contextHouseId) : undefined
  if (o.quick === 'rule') {
    scene.value = 'CONTRACT'
    send(prompts.value[0])
  } else if (o.quick === 'rent') send('帮我找近地铁的整租房')
  else if (context.value) send('这套房的租金和配套怎么样？')
})
onShow(() => {
  const user = me().userId
  if (owner.value && user !== owner.value) {
    reset()
    delete cache.GUIDE
    delete cache.CONTRACT
  }
  owner.value = user
  const retry = waiting
  waiting = null
  if (user && retry) send(retry.message, retry.review)
})
onHide(stop)
onUnload(stop)
</script>
<template>
  <view class="assistant">
    <view class="head">
      <view class="row modes" :class="{ locked: busy }"
        ><view class="slider" :class="{ right: !guide }" />
        <view class="fill" :class="{ chosen: guide }" @tap="switchScene('GUIDE')"
          >智能找房导购</view
        >
        <view class="fill" :class="{ chosen: !guide }" @tap="switchScene('CONTRACT')"
          >租务 / 合同排雷</view
        >
      </view>
      <view class="line actions" :class="{ locked: busy }">
        <text @tap="reset()">＋ 新建对话</text>
        <text v-if="owner" @tap="history()">历史会话</text>
        <text v-else @tap="go('login')">登录保存对话</text>
        <text class="link" v-if="guide" @tap="!busy && handoff()">{{
          passing ? '转接中…' : '转人工管家 ›'
        }}</text>
        <text v-else class="link" @tap="switchScene('GUIDE')">返回导购 ›</text>
      </view>
    </view>
    <view v-if="context" class="row context">
      <view class="fill cut" @tap="go('detail?id=' + context)"
        >关联房源　<text>{{ contextTitle }} ›</text></view
      >
      <text
        class="clear"
        @tap="clearContext()"
        >清除并新建</text
      ></view
    >
    <scroll-view scroll-y class="feed" :scroll-top="scroll">
      <view class="inside">
        <view v-if="!rows.length" class="intro">
          <view class="emblem"><image src="/static/advisor.svg" /></view>
          <view class="title">{{ guide ? '想住进怎样的家？' : '签约前，先看清条款' }}</view>
          <view class="sub">{{
            guide
              ? '告诉我预算、位置和生活偏好，我来筛选和对比。'
              : '问问押金、维修和账单，也可以发来合同条款。'
          }}</view>
          <view v-for="(q, i) in prompts" :key="q" class="suggest line" @tap="send(q)"
            ><image :src="'/static/' + (guide ? [0, 1, 3][i] : [3, 0, 2][i]) + 's.png'" /><text
              class="fill"
              >{{ q }}</text
            ><text class="arrow">↗</text></view
          >
        </view>
        <view v-for="(r, i) in rows" :key="r.id || i" class="turn">
          <view class="question break" v-if="r.role === 'USER'">{{ r.content }}</view>
          <AiReply
            v-else
            :reply="r"
            :pending="busy"
            :streaming="busy && i === rows.length - 1"
            @ask="send($event)"
            @expanded="i === rows.length - 1 && bottom()"
          />
        </view>
      </view>
    </scroll-view>
    <view class="compose">
      <view v-if="!guide" class="line review">
        <text @tap="!busy && ((contract = ''), send('解读我的当前租约', true))"
          >解读我的当前租约</text
        >
        <text @tap="!busy && (panel = 'paste')">粘贴合同条款排雷</text>
      </view>
      <view class="row entry" :class="{ focused }">
        <input
          class="fill entry-input"
          v-model="input"
          @focus="focused = true"
          @blur="focused = false"
          maxlength="1000"
          :disabled="busy"
          :placeholder="guide ? '描述需求，或追问刚才的房源…' : '输入租务或合同问题…'"
          confirm-type="send"
          @confirm="send(input)"
        />
        <button v-if="busy" class="entry-button stop" @tap="stop"><text class="square" />停止</button
        ><button v-else class="entry-button primary" :disabled="busy || !input.trim()" @tap="send(input)">
          发送
        </button>
      </view>
      <view class="sub hint">AI 内容仅供参考，房源与条款以实际签约为准</view>
    </view>
    <view class="mask" v-if="panel" @tap.self="panel = ''">
      <view class="sheet"
        ><view class="grip" />
        <view class="line name"
          >{{ panel === 'history' ? '历史会话' : '粘贴合同条款排雷'
          }}<text class="link" @tap="panel = ''">关闭</text></view
        >
        <template v-if="panel === 'paste'">
          <textarea
            v-model="contract"
            maxlength="3000"
            placeholder="粘贴需要分析的条款，请隐去姓名、证件号等隐私信息"
          />
          <view class="line sub"
            >{{ contract.length }} / 3000 字<button
              :disabled="!contract.trim()"
              class="primary"
              @tap="send('审查粘贴的合同条款', true)"
            >
              开始审查
            </button></view
          >
        </template>
        <scroll-view v-else scroll-y style="max-height: 60vh">
          <view class="empty" v-if="!sessions.length && !loading">暂无历史会话</view>
          <view class="line record" v-for="s in sessions" :key="s.id">
            <view class="fill" @tap="open(s)"
              ><view class="cut">{{ s.title || '新对话' }}</view
              ><view class="sub"
                ><text class="scene" :class="{ lease: s.scene !== 'GUIDE' }">{{
                  s.scene === 'GUIDE' ? '找房导购' : '租务合同'
                }}</text
                >　{{ formatTime(s.updateTime) }}</view
              ></view
            >
            <text class="remove" @tap="remove(s)">删除</text>
          </view>
        </scroll-view>
      </view>
    </view>
  </view>
</template>
<style scoped>
@import '../message-entry.css';
.assistant {
  display: flex;
  flex-direction: column;
  height: calc(100vh - var(--window-top, 0px));
  color: var(--color-text);
  background: var(--color-bg);
}
.head,
.sheet {
  background: var(--color-surface);
  padding: var(--space-2) var(--space-4);
}
.head {
  border-bottom: 1px solid var(--color-border);
  padding-bottom: var(--space-1);
  z-index: 1;
}
.modes {
  position: relative;
  text-align: center;
  padding: 8rpx;
  gap: 0;
  font-size: 27rpx;
  color: var(--color-text-secondary);
  border-radius: 90rpx;
  background: var(--gray-100);
}
.slider {
  position: absolute;
  left: 8rpx;
  top: 8rpx;
  bottom: 8rpx;
  width: calc(50% - 8rpx);
  border-radius: 80rpx;
  background: var(--color-primary);
  transition: transform 0.24s ease;
}
.right {
  transform: translateX(100%);
}
.modes .fill {
  position: relative;
  padding: 14rpx 0;
  transition: color 0.2s;
}
.chosen {
  color: white;
  font-weight: bold;
}
.locked {
  opacity: 0.68;
  pointer-events: none;
}
.context {
  padding: var(--space-1) var(--space-4);
  background: var(--color-surface-muted);
  color: var(--color-text-secondary);
  font-size: 25rpx;
}
.context .cut text {
  font-weight: bold;
}
.clear {
  font-size: 23rpx;
}
.actions,
.review {
  font-size: 25rpx;
  color: var(--color-text-secondary);
  margin: var(--space-1) 0 0;
}
.feed {
  flex: 1;
  height: 0;
  min-height: 0;
}
.inside {
  padding: 10rpx 26rpx 30rpx;
}
.intro {
  padding: clamp(16rpx, 4vh, 48rpx) var(--space-2) 0;
  text-align: center;
}
.emblem {
  width: 128rpx;
  height: 128rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 0 auto var(--space-3);
  background: var(--color-surface);
  border-radius: 50%;
}
.emblem image {
  width: 108rpx;
  height: 108rpx;
}
.intro .title {
  font-size: 46rpx;
  letter-spacing: 1rpx;
  margin: 0 0 12rpx;
}
.intro .sub {
  font-size: 26rpx;
  margin: 0 0 var(--space-4);
  color: var(--color-text-secondary);
}
.suggest {
  background: var(--color-surface);
  border-radius: var(--radius-lg);
  padding: var(--space-3);
  margin: var(--space-2) 0;
  border: 1px solid var(--color-border);
  min-height: 40px;
  text-align: left;
  transition: transform 0.16s;
}
.suggest:active {
  transform: scale(0.98);
}
.suggest image {
  width: 36rpx;
  height: 36rpx;
  margin-right: 4rpx;
}
.arrow {
  color: var(--color-primary);
  font-size: 34rpx;
  line-height: 1;
}
.turn {
  margin: 24rpx 0;
}
.question {
  width: fit-content;
  max-width: 88%;
  margin-left: auto;
  border-radius: 28rpx 8rpx 28rpx 28rpx;
  padding: 20rpx 26rpx;
  color: white;
  background: var(--g);
}
.compose,
.sheet {
  padding-bottom: calc(10rpx + env(safe-area-inset-bottom));
}
.stop {
  display: flex;
  align-items: center;
  gap: 10rpx;
  background: var(--color-surface-muted);
  color: var(--color-text-secondary);
}
.square {
  width: 19rpx;
  height: 19rpx;
  background: var(--color-primary);
  border-radius: 4rpx;
}
.hint {
  text-align: center;
  font-size: 21rpx;
  color: var(--color-text-tertiary);
}
.review {
  margin: 0 0 18rpx;
}
.review text {
  background: var(--color-surface-muted);
  color: var(--color-primary);
  padding: var(--space-1) 0;
  text-align: center;
  border: 1px solid var(--color-border-strong);
  border-radius: 50rpx;
  font-size: 25rpx;
  flex: 1;
}
.mask {
  position: fixed;
  inset: 0;
  background: rgba(22, 31, 46, .4);
  display: flex;
  align-items: flex-end;
  z-index: 8;
}
.sheet {
  width: 100%;
  border-radius: var(--radius-lg) var(--radius-lg) 0 0;
  padding: var(--space-2) var(--space-4) calc(var(--space-4) + env(safe-area-inset-bottom));
  animation: rise 0.25s ease-out;
  min-height: 46vh;
}
@keyframes rise {
  from {
    transform: translateY(100%);
  }
  to {
    transform: translateY(0);
  }
}
.grip {
  width: 74rpx;
  height: 8rpx;
  background: var(--gray-300);
  border-radius: 10rpx;
  margin: 0 auto 30rpx;
}
.sheet .link {
  font-size: 26rpx;
  font-weight: 400;
}
.sheet .primary {
  border-radius: 60rpx;
  padding: 20rpx 52rpx;
}
.record .scene {
  border-radius: 30rpx;
  padding: 4rpx 12rpx;
  font-size: 21rpx;
  background: var(--color-surface-muted);
  color: var(--color-text-secondary);
}
.record .lease {
  background: var(--color-warning-bg);
  color: var(--color-warning-fg);
}
.sheet .record {
  padding: 26rpx 0;
}
.sheet .name {
  margin-bottom: 28rpx;
}
.sheet textarea {
  background: var(--color-surface-muted);
  border-radius: 18rpx;
  width: 100%;
  height: 34vh;
  border: 1px solid var(--color-border);
  margin-bottom: 25rpx;
  padding: 20rpx;
}
.record {
  border-top: 1px solid var(--color-border);
  padding: 18rpx 0;
}
.record .remove {
  font-size: 24rpx;
  color: var(--color-danger-fg);
}
.actions text, .review text, .modes .fill, .sheet .link, .remove, .clear {
  display: flex;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
  min-height: 34px;
  min-width: 34px;
}
.context .cut {
  min-height: 34px;
  line-height: 34px;
}
.record .fill { min-height: 34px; }
@media (max-height: 640px) {
  .intro { padding-top: var(--space-2); }
  .emblem { width: 92rpx; height: 92rpx; margin-bottom: var(--space-2); }
  .emblem image { width: 76rpx; height: 76rpx; }
  .intro .title { font-size: var(--heading-md); margin-bottom: var(--space-1); }
  .intro .sub { margin-bottom: var(--space-2); }
  .suggest { padding: var(--space-2) var(--space-3); margin: var(--space-1) 0; }
  .inside { padding-bottom: var(--space-1); }
  .review { margin-bottom: var(--space-1); }
}
</style>
