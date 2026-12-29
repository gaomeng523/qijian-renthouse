import { randomUUID } from 'node:crypto'
import { setTimeout as sleep } from 'node:timers/promises'
import { display } from '../src/shared.js'

const defaults = [
  [
    'DEPOSIT',
    '栖间租赁签约、押金与退租结算细则',
    '## 提前退租\n提前退租先核对通知期限及违约金计算方式。押金不能直接等同违约金，要求逐项列明扣款理由并保留凭证。\n## 押金退还\n退房交接时核对房屋、钥匙与费用清单，双方签字，写明押金余额和退款日期。',
  ],
  [
    'REPAIR',
    '房屋日常维修与设施损坏权责划分标准',
    '## 日常维修\n空调、热水器等设备自然损坏时及时报修，由出租方安排检修。留存照片和沟通记录。\n## 人为损坏\n因使用不当造成的损坏应核实原因、维修报价和折旧后协商赔偿。',
  ],
  [
    'BILL',
    '租金账单、水电燃气与物业费用计收规则',
    '## 水电计费\n入住及退租时拍摄水电表底数，核对电费单价、用量与原始账单，明确物业费承担人。\n## 租金支付\n核对账单周期、收款人、付款日和逾期责任，保留转账凭证。',
  ],
  [
    'CONTRACT',
    '常见租房合同风险条款与避坑指南',
    '## 违约责任\n警惕押金一律不退、单方涨租和任意解约，要求补充对等责任与金额上限。\n## 转租与续租\n转租应取得书面同意，续租前确认租金、期限及提前通知条件。',
  ],
]
function fail(message, status = 400) {
  throw Object.assign(Error(message), { status })
}
function page(rows, { pageNo = 1, pageSize = 10 }) {
  return {
    list: rows.slice((pageNo - 1) * pageSize, pageNo * pageSize),
    totals: rows.length,
    totalPages: Math.ceil(rows.length / pageSize),
  }
}
function chunks(doc) {
  const pieces = [],
    path = []
  for (const line of doc.markdownContent.split('\n')) {
    const h = line.match(/^(#{1,3})\s+(.+)/)
    if (h) {
      path.length = h[1].length - 1
      path.push(h[2])
      continue
    }
    for (const content of line.trim().match(/.{1,420}/g) || []) {
      const chunkId = doc.id * 10000 + pieces.length
      pieces.push({
        docId: doc.id,
        docTitle: doc.title,
        category: doc.category,
        chunkId,
        pointUuid: 'demo-' + chunkId,
        sectionPath: path.filter(Boolean).join(' > ') || doc.title,
        content,
      })
    }
  }
  return pieces
}
// 演示用字符与短语匹配，保留两路召回及重排的原始名次
function retrieve(docs, query, topK) {
  const terms = [...new Set(query.match(/[\u4e00-\u9fa5a-z0-9]/gi))]
  const pairs = terms.map((_, i) => query.slice(i, i + 2)).filter((t) => t.length === 2)
  const count = (words, s) => words.filter((t) => s.includes(t)).length
  const rows = docs
    .filter((d) => d.status)
    .flatMap(chunks)
    .map((r) => {
      const n = count(pairs, r.content),
        heading = count(pairs, r.sectionPath)
      const sims = count(terms, r.docTitle + r.content)
      return {
        ...r,
        keywordHit: n > 0,
        keywordScore: n,
        vectorScore: (sims + 1) / (terms.length + 2),
        rerankScore: 1 - 1 / (1 + n + heading * 3 + sims * 0.1),
      }
    })
  function rank(key, dest) {
    rows.sort((a, b) => b[key] - a[key]).forEach((r, i) => (r[dest] = i + 1))
  }
  rank('vectorScore', 'vectorRank')
  rank('keywordScore', 'keywordRank')
  for (const r of rows) {
    if (!r.keywordHit) r.keywordRank = null
    r.rrfScore = 1 / (60 + r.vectorRank) + (r.keywordRank ? 1 / (60 + r.keywordRank) : 0)
  }
  rank('rrfScore', 'rrfRank')
  rank('rerankScore', 'finalRank')
  rows.forEach((r) => (r.rankChange = r.rrfRank - r.finalRank))
  return {
    hits: rows.slice(0, topK),
    candidates: rows,
    candidateCount: rows.length,
    denseAvailable: true,
    reranked: !!rows.length,
    elapsedMs: 78 + rows.length * 9,
    embeddingTokens: query.length,
    rerankTokens: rows.reduce((v, r) => v + r.content.length, 0),
  }
}
function card(h) {
  const a = display(h)
  const {
    id,
    title,
    cityName,
    regionName,
    communityName,
    coverImage,
    price,
    area,
    floor,
    totalFloor,
  } = a
  return {
    id,
    title,
    cityName,
    regionName,
    communityName,
    coverImage,
    price,
    area,
    floor,
    totalFloor,
    unitPrice: area ? +(price / area).toFixed(2) : null,
    rentTypeText: a.rentTypeName,
    roomNumText: a.roomNumName,
    positionText: a.positionName,
    tags: a.tagNames,
    devices: a.deviceNames,
    differentDevices: [],
  }
}
const day = (n) => new Date(Date.now() + 8 * 3600000 + n * 86400000).toISOString().slice(0, 10)
function slot(q) {
  const date =
    q.match(/\d{4}-\d\d-\d\d/)?.[0] ||
    (/大后天/.test(q)
      ? day(3)
      : /后天/.test(q)
        ? day(2)
        : /明天/.test(q)
          ? day(1)
          : /今天/.test(q)
            ? day(0)
            : '')
  const t = q.match(/(\d{1,2}|十[一二]?|[一二三四五六七八九])(?:点|时|:|：)(\d{1,2}|半)?/)
  if (!date || !t) return
  let hour = Number(t[1]) || '零一二三四五六七八九十'.indexOf(t[1])
  if (t[1] === '十一') hour = 11
  if (t[1] === '十二') hour = 12
  if (/下午|晚上/.test(q) && hour < 12) hour += 12
  return (
    date +
    ' ' +
    String(hour).padStart(2, '0') +
    ':' +
    String(t[2] === '半' ? 30 : t[2] || 0).padStart(2, '0') +
    ':00'
  )
}
export function createAiDemo({ tenant, admin, houses, orders, visits, now, simulate }) {
  let id = 80000001,
    lastSyncTime = now(),
    pointCount = houses.filter((h) => h.status === 'UP').length
  const docs = [],
    sessions = [],
    logs = [],
    drafts = new Map(),
    rates = new Map()
  const profile = {
    userId: tenant.userId,
    budgetMin: 2500,
    budgetMax: 4500,
    preferredRegions: '上城区',
    preferredRoomNum: 'two',
    rentType: 'whole',
    featureTags: '近地铁,采光好',
    intentLevel: 'MEDIUM',
    aiSummary: '优先推荐交通方便的整租房，跟进可看房时间。',
    updateTime: now(),
  }
  function save({ id: key, title, category = 'RULE', markdownContent, status = 1 }) {
    if (!title?.trim() || !markdownContent?.trim()) fail('请填写标题和正文')
    const d = key ? docs.find((x) => x.id == key) : { id: id++ }
    if (!d) fail('文档不存在')
    Object.assign(d, { title, category, markdownContent, status: +status, updateTime: now() })
    d.chunkCount = chunks(d).length
    if (!key) docs.unshift(d)
    return d.id
  }
  function init() {
    if (docs.length) return 0
    for (const [category, title, markdownContent] of defaults)
      save({ title, category, markdownContent: '# ' + title + '\n' + markdownContent })
    return docs.length
  }
  init()
  function audit(scene, extra = {}) {
    const promptTokens = 180 + (id % 37) * 14,
      completionTokens = scene === 'RAG_DEBUG' ? 0 : 60 + (id % 23) * 6
    const r = {
      id: id++,
      traceId: randomUUID(),
      sessionId: null,
      userId: tenant.userId,
      scene,
      modelName: scene === 'RAG_DEBUG' ? 'gte-rerank' : 'qwen-plus',
      promptTokens,
      completionTokens,
      totalTokens: promptTokens + completionTokens,
      estimatedCost: (promptTokens * 0.8 + completionTokens * 2) / 1e6,
      ttftMs: ['CHAT_GUIDE', 'CONTRACT_RAG'].includes(scene) ? 230 + (id % 23) * 13 : null,
      totalLatencyMs: 900 + (id % 19) * 52,
      toolsCalled: '',
      ragHitCount: 0,
      status: 'SUCCESS',
      errorMsg: null,
      createTime: now(),
      ...extra,
    }
    logs.unshift(r)
    return r
  }
  for (let d = 6; d >= 0; d--)
    for (let j = 0; j < [11, 17, 12, 21, 14, 19, 12][6 - d]; j++) {
      const scene = ['CHAT_GUIDE', 'CONTRACT_RAG', 'CHAT_GUIDE', 'PROFILE_EXTRACT', 'RAG_DEBUG'][
        j % 5
      ]
      audit(scene, {
        createTime: day(-d) + ' ' + String(j).padStart(2, '0') + ':12:00',
        status: j === 7 ? 'FALLBACK' : j === 18 ? 'ERROR' : 'SUCCESS',
        toolsCalled: scene === 'CHAT_GUIDE' ? (j === 7 ? '!searchHouses' : 'searchHouses') : '',
        ragHitCount: scene.includes('RAG') ? 3 : 0,
        errorMsg: j === 7 ? '检索超时，已切换条件查询' : j === 18 ? '模型暂不可用' : null,
      })
    }
  function overview() {
    const sum = (k, rows = logs) => rows.reduce((v, r) => v + r[k], 0)
    const trends = Array.from({ length: 7 }, (_, i) => {
      const rows = logs.filter((r) => r.createTime.startsWith(day(i - 6)))
      return { day: day(i - 6), requests: rows.length, totalTokens: sum('totalTokens', rows) }
    })
    const scenes = {},
      tools = logs.flatMap((r) => r.toolsCalled.split(',').filter(Boolean)),
      failedTools = tools.filter((t) => t.startsWith('!')).length
    logs.forEach((r) => (scenes[r.scene] = (scenes[r.scene] || 0) + 1))
    return {
      todayRequests: trends[6].requests,
      totalRequests: logs.length,
      scenes,
      trends,
      promptTokens: sum('promptTokens'),
      completionTokens: sum('completionTokens'),
      totalTokens: sum('totalTokens'),
      estimatedCost: sum('estimatedCost'),
      avgTtftMs: Math.round(sum('ttftMs') / logs.filter((r) => r.ttftMs != null).length),
      avgLatencyMs: Math.round(sum('totalLatencyMs') / logs.length),
      toolCount: tools.length,
      failedTools,
      toolSuccessRate: +(100 - (100 * failedTools) / tools.length).toFixed(2),
    }
  }
  function conflict(appointTime) {
    const t = Date.parse(appointTime.replace(' ', 'T') + '+08:00')
    if (!Number.isFinite(t) || t <= Date.now() || t > Date.now() + 7 * 86400000)
      return '请选择未来七天内的有效时间。'
    if (
      visits.some(
        (v) =>
          v.userId == tenant.userId && v.status !== 'CANCELLED' && v.appointTime === appointTime,
      )
    )
      return '这个时间你已有预约，请换个时间。'
  }
  const up = () => houses.filter((h) => h.status === 'UP')
  const owned = (key) =>
    sessions.find((s) => s.id == key && s.userId === tenant.userId) || fail('会话不存在', 403)

  async function stream(p, review, userId, res) {
    const scene = review ? 'CONTRACT' : p.scene || 'GUIDE'
    if (
      !['GUIDE', 'CONTRACT'].includes(scene) ||
      (!review && (!p.message?.trim() || p.message.length > 1000)) ||
      p.contractText?.length > 3000 ||
      (p.contractText && p.orderId)
    )
      fail('请检查场景与输入长度')
    const q = review
      ? p.contractText
        ? '审查粘贴的合同条款'
        : '解读我的当前租约'
      : p.message.trim()
    const s =
      p.sessionId && userId
        ? owned(p.sessionId)
        : {
            id: userId ? id++ : null,
            userId,
            scene,
            title: q.slice(0, 24),
            contextHouseId: p.contextHouseId,
            createTime: now(),
            messages: [],
            picks: [],
            filters: {},
          }
    if (s.scene !== scene) fail('请新建会话')
    if (userId) {
      if (p.sessionId) sessions.splice(sessions.indexOf(s), 1)
      sessions.unshift(s)
    }
    s.updateTime = now()
    const userMessageId = id++,
      traceId = randomUUID(),
      sessionId = s.id,
      messageId = userId ? id++ : null
    const common = { sessionId, traceId, createTime: now() }
    const cards = {},
      tools = []
    const send = (name, data) =>
      res.write('event: ' + name + '\ndata: ' + JSON.stringify(data) + '\n\n')
    const step = (step, label) => {
      tools.push(step)
      send('tool_status', { step, label })
    }
    res.writeHead(200, {
      'Content-Type': 'text/event-stream; charset=utf-8',
      'Cache-Control': 'no-cache',
      'X-Accel-Buffering': 'no',
      Connection: 'keep-alive',
    })
    res.flushHeaders()
    send('meta', { sessionId, messageId, traceId, scene })
    let content = '',
      error = ''
    const contract = scene === 'CONTRACT'
    const items = up(),
      context = items.find((h) => h.id == s.contextHouseId)
    const book = /预约|约.*看|看房时间|约明|约后|帮我约/.test(q) || s.waiting
    const compare = /对比|比较|哪套/.test(q)
    const region = items.find((h) => h.regionName && q.includes(h.regionName))?.regionName
    const max = Number(q.match(/\d{4,5}/)?.[0])
    if (!userId && (book || /我的.*(合同|租约|账单)/.test(q))) {
      content = '请先登录租客账号，再查询个人信息或预约看房。'
    } else if (contract) {
      step('retrieve', '正在检索租务条款…')
      const lease = orders
        .filter(
          (o) =>
            o.tenantId == userId &&
            (!p.orderId || p.orderId == o.id) &&
            ['ACTIVE', 'PENDING_PAY'].includes(o.status),
        )
        .sort((a, b) => Number(b.status === 'ACTIVE') - Number(a.status === 'ACTIVE'))[0]
      if (review && !p.contractText && !lease) error = '暂无可解读的本人租约，可粘贴条款审查。'
      const body = review ? p.contractText || lease?.contractRemark || '押金退还' : q
      const { hits } = retrieve(docs, body, 3)
      cards.citations = hits.map(
        ({ docId, chunkId, docTitle, sectionPath, content, rerankScore }, i) => ({
          index: i + 1,
          docId,
          chunkId,
          docTitle,
          sectionPath,
          snippet: content,
          rerankScore,
        }),
      )
      const cite = hits.length ? ' [1]' : ''
      if (review) {
        content =
          (!p.contractText && lease
            ? lease.houseTitle +
              ' · 月租 ¥' +
              lease.monthlyRent +
              ' · 押金 ¥' +
              lease.deposit +
              '\n'
            : '') +
          (/一律|不退|概不|免责|全部承担/.test(body)
            ? '🔴 **高风险** 留意绝对免责或不退押金的表述，建议约定双向责任和扣款上限。' +
              cite +
              '\n'
            : '') +
          '🟡 **需留心** 写明退租通知期限、费用分摊和维修责任。' +
          cite +
          '\n🟢 **常规合理** 按表结算、凭清单交接是便于双方核对的做法。'
      } else
        content = hits.length
          ? hits
              .slice(0, 2)
              .map((r, i) => r.content + ' [' + (i + 1) + ']')
              .join('\n')
          : '暂未检索到启用的规则，请咨询管家。'
    } else if (book && !compare) {
      step('checkAppointmentSlots', '正在核对可预约时段…')
      const index = /第[四4]/.test(q) ? 3 : /第[三3]/.test(q) ? 2 : /第[二2]/.test(q) ? 1 : 0
      const key =
        items.find((h) => q.includes(h.communityName))?.id ||
        q.match(/#(\d+)/)?.[1] ||
        (/第/.test(q)
          ? s.picks[index]
          : s.waiting?.key || context?.id || (s.picks.length === 1 ? s.picks[0] : null))
      const h = items.find((h) => h.id == key),
        appointTime = slot(q) || s.waiting?.appointTime
      s.waiting = { key, appointTime }
      if (!h) content = '想看哪套房？请告诉我推荐顺序或小区名。'
      else if (!appointTime)
        content = '你想什么时候看房？请给出未来七天的具体时间，例如明天下午3点。'
      else if (conflict(appointTime)) {
        content = conflict(appointTime)
        s.waiting.appointTime = null
      } else {
        s.waiting = null
        step('proposeAppointment', '正在准备预约确认卡…')
        const confirmToken = randomUUID()
        const a = (cards.action_confirm = {
          actionType: 'CREATE_APPOINTMENT',
          confirmToken,
          status: 'WAIT_CONFIRM',
          houseId: h.id,
          houseTitle: h.title,
          appointTime,
          userName: tenant.nickName,
          userPhone: tenant.phoneNumber,
          remark: '',
          expiresInSeconds: 600,
          expiresAt: Date.now() + 600000,
        })
        drafts.set(confirmToken, { userId, s, messageId, a })
        content = '请核对时间与联系方式，点击确认后才会提交预约。'
      }
    } else if (compare) {
      step('compareHouses', '正在对比租金与配套…')
      const ids = [...q.matchAll(/#(\d+)/g)].map((m) => +m[1])
      const keys = ids.length
        ? ids
        : s.picks.length
          ? s.picks
          : [...new Set([context?.id, ...items.map((h) => h.id)].filter(Boolean))]
      const group = keys
        .map((k) => items.find((h) => h.id === k))
        .filter(Boolean)
        .slice(0, /三|3套/.test(q) ? 3 : 2)
        .map(card)
      if (group.length < 2) content = '请先选出至少两套上架房源。'
      else {
        s.picks = group.map((h) => h.id)
        group.forEach(
          (h) =>
            (h.differentDevices = h.devices.filter(
              (d) => !group.every((g) => g.devices.includes(d)),
            )),
        )
        cards.comparison_card = group
        content =
          '**' +
          [...group].sort((a, b) => a.price - b.price)[0].communityName +
          '** 月租更低。建议同时核对面积单价与家电配置。'
      }
    } else {
      step('searchHouses', '正在检索匹配房源…')
      if (/不限|重新找/.test(q)) s.filters = {}
      const f = s.filters
      if (max) f.max = max
      if (region) f.region = region
      const room = q.match(/([一二两三四1-4])居/)?.[1]
      if (room)
        f.room = {
          一: 'one',
          二: 'two',
          两: 'two',
          三: 'three',
          四: 'four',
          1: 'one',
          2: 'two',
          3: 'three',
          4: 'four',
        }[room]
      if (/整租|合租/.test(q)) f.type = q.includes('合租') ? 'shared' : 'whole'
      const select = (ratio) =>
        items.filter(
          (h) =>
            (!f.max || h.price <= f.max * ratio) &&
            (!f.region || h.regionName === f.region) &&
            (!f.room || h.roomNum === f.room) &&
            (!f.type || h.rentType === f.type),
        )
      let list = select(1)
      if (!list.length) {
        content = '暂时没有完全匹配的房源。'
        list = select(1.15)
        if (list.length) content += '以下备选放宽了 15% 预算。\n'
      }
      const score = (h) => [...h.tags, ...h.devices].filter((x) => q.includes(x)).length
      let picks = list.map(card).sort((a, b) => score(b) - score(a))
      if (context && /这套/.test(q)) picks = [card(context)]
      else if (context && picks.some((h) => h.id === context.id))
        picks = [card(context), ...picks.filter((h) => h.id !== context.id)]
      cards.house_cards = picks.slice(0, 4)
      s.picks = cards.house_cards.map((h) => h.id)
      const first = picks[0]
      if (first)
        content +=
          '为你精选了 **' +
          s.picks.length +
          ' 套** 房源。' +
          first.communityName +
          '，' +
          first.area +
          '㎡，月租 ¥' +
          first.price +
          '，' +
          first.tags.join('、') +
          '。可以继续对比或约看。'
      if (userId)
        Object.assign(profile, {
          featureTags:
            ['近地铁', '采光好', '可做饭', '宽带', '洗衣机', '电梯', '冰箱']
              .filter((t) => q.includes(t))
              .join(',') || profile.featureTags,
          budgetMin: f.max && f.max < profile.budgetMin ? null : profile.budgetMin,
          budgetMax: f.max || profile.budgetMax,
          preferredRegions: f.region || profile.preferredRegions,
          preferredRoomNum: f.room || profile.preferredRoomNum,
          rentType: f.type || profile.rentType,
          updateTime: now(),
        })
    }
    const entry = audit(contract ? 'CONTRACT_RAG' : 'CHAT_GUIDE', {
      traceId,
      sessionId,
      userId,
      toolsCalled: tools.join(','),
      ragHitCount: cards.citations?.length || 0,
      status: error ? 'ERROR' : 'SUCCESS',
      errorMsg: error || null,
    })
    if (error) {
      send('error', { traceId, message: error })
      return res.end()
    }
    await sleep(230)
    for (const [event, data] of Object.entries(cards)) send(event, data)
    for (const part of content.match(/[\s\S]{1,6}/gu) || []) {
      if (res.destroyed) return
      await sleep(50)
      send('delta', { content: part })
    }
    if (userId) {
      s.messages.push(
        { ...common, id: userMessageId, role: 'USER', content: q },
        { ...common, id: messageId, role: 'ASSISTANT', content, cardsJson: JSON.stringify(cards) },
      )
      if (!contract) {
        if (book)
          Object.assign(profile, {
            intentLevel: 'HIGH',
            aiSummary: '已表达约看意向，请优先核实看房时间与到达路线。',
          })
        audit('PROFILE_EXTRACT', { sessionId })
      }
    }
    const { promptTokens, completionTokens, totalTokens, ttftMs, totalLatencyMs, status } = entry
    send('done', { promptTokens, completionTokens, totalTokens, ttftMs, totalLatencyMs, status })
    res.end()
  }

  return function route(path, p, req, res) {
    const token = req.headers.authorization,
      userId = token === 'Bearer local-demo' ? tenant.userId : 0
    const key = path.split('/').pop()
    const expected = /^(session|admin\/knowledge)\/\d+$/.test(path)
      ? 'DELETE'
      : /\/(stream|save|init|debug-retrieve|rebuild|confirm-action|handoff)$/.test(path)
        ? 'POST'
        : 'GET'
    if (req.method !== expected) fail('请求方式不支持', 405)
    for (const [token, d] of drafts) {
      if (d.a.expiresAt > Date.now()) continue
      drafts.delete(token)
      d.a.status = 'EXPIRED'
      delete d.a.confirmToken
      const m = d.s.messages.find((m) => m.id === d.messageId)
      if (m) m.cardsJson = JSON.stringify({ action_confirm: d.a })
    }
    if (path === 'nologin/health')
      return { status: 'UP', apiKeyConfigured: false, qdrantOnline: true }
    if (path.startsWith('admin/')) {
      if (token !== 'Bearer local-admin') fail('请使用管理账号登录', 403)
      if (path.startsWith('admin/profile/')) return key == tenant.userId ? profile : null
      switch (path) {
        case 'admin/monitor/overview':
          return overview()
        case 'admin/monitor/logs':
          return page(
            logs.filter(
              (r) =>
                ['scene', 'status', 'userId'].every((k) => !p[k] || r[k] == p[k]) &&
                [r.traceId, r.modelName, r.toolsCalled, r.errorMsg]
                  .join(' ')
                  .toLowerCase()
                  .includes((p.keyword || '').toLowerCase()),
            ),
            p,
          )
        case 'admin/house-index/status':
          return { upCount: up().length, pointCount, qdrantOnline: true, lastSyncTime }
        case 'admin/house-index/rebuild':
          lastSyncTime = now()
          return (pointCount = up().length)
        case 'admin/knowledge/init':
          return init()
        case 'admin/knowledge/list':
          return page(docs, p)
        case 'admin/knowledge/save':
          return save(p)
        case 'admin/knowledge/debug-retrieve': {
          if (!p.query?.trim() || p.query.length > 512 || p.topK < 1 || p.topK > 20)
            fail('请检查问题及 Top-K')
          const r = retrieve(docs, p.query, p.topK || 4)
          audit('RAG_DEBUG', {
            userId: admin.userId,
            ragHitCount: r.hits.length,
            totalLatencyMs: r.elapsedMs,
          })
          return r
        }
      }
      if (req.method === 'DELETE' && /^admin\/knowledge\/\d+$/.test(path)) {
        const i = docs.findIndex((d) => d.id == key)
        if (i < 0) fail('文档不存在')
        docs.splice(i, 1)
        return true
      }
      fail('接口不存在', 404)
    }
    if (!userId && path !== 'nologin/chat/stream') fail('请先登录', 401)
    if (['nologin/chat/stream', 'contract/review/stream'].includes(path)) {
      const recent = (rates.get(userId) || []).filter((t) => t > Date.now() - 60000)
      if (recent.length >= 15) fail('请求过于频繁，请稍后再试', 429)
      rates.set(userId, [...recent, Date.now()])
      return stream(p, path.startsWith('contract'), userId, res)
    }
    if (path === 'session/list')
      return sessions.map(({ messages, picks, filters, waiting, ...s }) => s)
    if (/^session\/\d+\/messages$/.test(path)) return owned(path.split('/')[1]).messages
    if (req.method === 'DELETE' && /^session\/\d+$/.test(path)) {
      const s = owned(key)
      sessions.splice(sessions.indexOf(s), 1)
      for (const [k, d] of drafts) if (d.s === s) drafts.delete(k)
      return true
    }
    if (path === 'agent/confirm-action') {
      const d = drafts.get(p.confirmToken)
      if (!d || d.userId !== userId || d.a.expiresAt <= Date.now())
        fail('凭据已失效，请查看我的预约', 409)
      const { a, s, messageId } = d
      const userPhone = p.userPhone || a.userPhone,
        remark = p.remark || ''
      if (!/^1\d{10}$/.test(userPhone) || remark.length > 255) fail('请检查手机号或备注')
      drafts.delete(p.confirmToken)
      if (conflict(a.appointTime) || !up().some((h) => h.id === a.houseId))
        fail('档期冲突或房源已下架', 409)
      const appointmentId = simulate('/order/appointment/create', {
        userId,
        userPhone,
        remark,
        houseId: a.houseId,
        userName: a.userName,
        appointTime: a.appointTime,
      })
      const result = { appointmentId, status: 'SUBMITTED', appointmentStatus: 'PENDING' }
      Object.assign(a, result, { userPhone, remark })
      delete a.confirmToken
      const m = s.messages.find((m) => m.id === messageId)
      if (m) m.cardsJson = JSON.stringify({ action_confirm: a })
      return result
    }
    if (path === 'chat/handoff') {
      const s = owned(p.sessionId)
      if (s.scene !== 'GUIDE' || (p.targetId && p.targetId != admin.userId))
        fail('请选择导购会话与有效管家')
      const h = houses.find((h) => h.id == (p.houseId || s.contextHouseId || s.picks[0]))
      const targetId = admin.userId
      const chat = simulate('/chat/session/create', {
        userId,
        userName: tenant.nickName,
        targetId,
        targetName: admin.nickName,
        houseId: h?.id,
        houseTitle: h?.title || '找房咨询',
      })
      const asks = s.messages.filter((m) => m.role === 'USER')
      const summary = [h?.title, asks[0]?.content, asks.at(-1)?.content]
        .filter((v, i, a) => v && a.indexOf(v) === i)
        .join(' · ')
        .replace(/1\d{10}/g, '（电话已隐藏）')
        .slice(0, 120)
      simulate('/chat/message/send', {
        sessionId: chat.id,
        houseId: h?.id,
        senderId: userId,
        senderName: tenant.nickName,
        receiverId: targetId,
        receiverName: admin.nickName,
        msgType: 'TEXT',
        content: '【AI 导购摘要】' + summary,
      })
      s.handoffSessionId = chat.id
      return { chatSessionId: chat.id, targetId, houseId: h?.id, summary }
    }
    fail('接口不存在', 404)
  }
}
