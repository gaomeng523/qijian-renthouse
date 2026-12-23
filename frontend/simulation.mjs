import { createAiDemo } from './ai-demo.mjs'
// Local, non-persistent data for reviewing both clients together.
const tenant = { userId: 21, nickName: '沈一航', phoneNumber: '13800000001' },
  admin = { userId: 10, nickName: '林悦' }
let serial = 100
const now = () => new Date(Date.now() + 8 * 3600000).toISOString().slice(0, 19).replace('T', ' ')
const houses = [
  '春江花月',
  '绿城桂花园',
  '滨江金色海岸',
  '万科西庐',
  '钱塘春晓',
  '采荷新村',
  '紫金庭园',
  '东方郡',
].map((communityName, i) => ({
  id: i + 1,
  title:
    communityName +
    ' · ' +
    [
      '南向阳光两居',
      '落地窗一居',
      '朝南主卧',
      '明亮大两居',
      '江景一居',
      '舒适次卧',
      '精装三居',
      '精致一居',
    ][i],
  communityName,
  cityName: '杭州',
  cityId: 330100,
  regionName: ['上城区', '西湖区', '滨江区'][i % 3],
  area: [76, 48, 24, 82, 42, 18, 112, 46][i],
  roomNum: ['two', 'one', 'three', 'two', 'one', 'two', 'three', 'one'][i],
  price: [4200, 3200, 1850, 3950, 2800, 1600, 5200, 3050][i],
  rentType: i % 3 === 2 ? 'shared' : 'whole',
  position: 'south',
  floor: 6,
  totalFloor: 12,
  landlordId: 10,
  landlordName: '林悦',
  address: communityName + ' 6 幢',
  tags: [i % 2 ? 'with_elevator' : 'subway', 'high_decoration'],
  devices: ['washer', 'heater', 'soft', ...(i % 2 ? ['icebox', 'hood'] : ['broadband', 'cook'])],
  description: '采光充足，配备常用家电。小区周边有生鲜超市，欢迎预约看房。',
  images: [],
  coverImage: '/photos/' + i + '.jpg',
  status: 'UP',
}))
const visits = houses.map((h, i) => ({
  id: 30 + i,
  houseId: h.id,
  houseTitle: h.title,
  userId: 60 + i,
  userName: ['林晓雨', '陈嘉宁', '陆瑶', '周宇', '王佳', '叶青', '杜远', '李夏'][i],
  userPhone: '1380000020' + i,
  appointTime: new Date(Date.now() + (i + 1) * 86400000).toISOString().slice(0, 10) + ' 09:00:00',
  status: [
    'PENDING',
    'CONFIRMED',
    'PENDING',
    'PENDING',
    'COMPLETED',
    'CONFIRMED',
    'COMPLETED',
    'CANCELLED',
  ][i],
}))
const favorites = [],
  history = [],
  orders = [],
  bills = [],
  tickets = [],
  sessions = [],
  messages = [],
  notices = []
const eq = (x, y) => String(x) === String(y)
function notify(content) {
  notices.unshift({ id: serial++, title: '服务进度更新', content, createTime: now(), isRead: 0 })
}
// 用同一套订单与房源状态演示“解读我的当前租约”。
const leased = houses[houses.length - 1]
leased.status = 'RENTING'
simulate('/order/rental/create', {
  tenantId: tenant.userId,
  tenantName: tenant.nickName,
  tenantPhone: tenant.phoneNumber,
  houseId: leased.id,
  startDate: now().slice(0, 10),
  leaseMonths: 12,
  contractRemark: '按月支付，押金退还前双方核对水电表底数与维修清单。',
}).status = 'ACTIVE'
const ai = createAiDemo({ tenant, admin, houses, orders, visits, now, simulate })
export function simulate(route, p, req, res) {
  if (route.startsWith('/ai/')) return ai(route.slice(4), p, req, res)
  const page = (list) => ({
    list: list.slice(((p.pageNo || 1) - 1) * p.pageSize, (p.pageNo || 1) * p.pageSize),
    totals: list.length,
    totalPages: Math.ceil(list.length / p.pageSize),
  })
  const find = (a, id = p.id) => a.find((r) => eq(r.id, id))
  const house = find(houses, p.houseId || p.id)
  const add = (a, o) => {
    const r = { ...o, id: serial++, createTime: now() }
    a.unshift(r)
    return r
  }
  const snapshot = () => ({
    houseId: house.id,
    houseTitle: house.title,
    housePrice: house.price,
    coverImage: house.coverImage,
  })
  switch (route) {
    case '/admin/sys_user/login/password':
      return { accessToken: 'local-admin' }
    case '/portal/user/login/code':
      return { accessToken: 'local-demo' }
    case '/admin/sys_user/login_info/get':
      return admin
    case '/portal/user/login_info/get':
      return tenant
    case '/portal/user/logout':
      return true
    case '/portal/user/edit':
      Object.assign(tenant, { nickName: p.nickName, avatar: p.avtar })
      return true
    case '/admin/app_user/list/search':
      return page(
        [tenant].filter(
          (r) => r.nickName.includes(p.nickName || '') && r.phoneNumber.includes(p.phoneNumber || ''),
        ),
      )
    case '/admin/argument/list':
      return page([{ id: 1, name: '演示城市', configKey: 'city', remark: '杭州' }])
    case '/portal/home/nologin/dicts':
      return {}
    case '/portal/home/nologin/hot_cities':
      return [{ id: 330100, name: '杭州' }]
    case '/house/admin/list':
    case '/portal/home/nologin/houses': {
      const status = route.includes('portal') ? 'UP' : p.status
      const a = houses.filter(
        (h) =>
          (!status || status === h.status) &&
          (!p.cityId || eq(p.cityId, h.cityId)) &&
          (!p.roomNum || p.roomNum === h.roomNum) &&
          (!p.rentType || p.rentType === h.rentType) &&
          (!p.tags || h.tags.includes('subway')) &&
          (!p.maxPrice || h.price <= p.maxPrice) &&
          (h.title + h.address + h.regionName).includes(p.keyword || ''),
      )
      if (p.sortBy)
        a.sort((a, b) =>
          p.sortBy === 'area_desc'
            ? b.area - a.area
            : p.sortBy === 'price_asc'
              ? a.price - b.price
              : b.price - a.price,
        )
      return page(a)
    }
    case '/house/nologin/detail':
    case '/house/admin/detail':
      return house
    case '/house/admin/status':
      house.status = p.status
      return true
    case '/house/add_or_edit':
      return house ? Object.assign(house, p).id : add(houses, p).id
    case '/order/favorite/list':
      return favorites
    case '/order/favorite/check':
      return favorites.some((f) => eq(f.houseId, p.houseId))
    case '/order/favorite/toggle': {
      const i = favorites.findIndex((f) => eq(f.houseId, p.houseId))
      if (i >= 0) {
        favorites.splice(i, 1)
        return false
      }
      add(favorites, snapshot())
      return true
    }
    case '/order/history/record': {
      const i = history.findIndex((r) => eq(r.houseId, p.houseId))
      if (i >= 0) history.splice(i, 1)
      add(history, { ...snapshot(), browseTime: now() })
      return true
    }
    case '/order/history/list':
      return history
    case '/order/history/clear':
      history.length = 0
      return true
    case '/order/appointment/list':
      return visits.filter((v) => !p.userId || eq(v.userId, p.userId))
    case '/order/appointment/create':
      return add(visits, { ...p, houseTitle: house.title, status: 'PENDING' }).id
    case '/order/appointment/status': {
      const r = find(visits)
      r.status = p.status
      if (eq(r.userId, tenant.userId))
        notify(
          r.houseTitle +
            ' · ' +
            { CONFIRMED: '预约已确认', COMPLETED: '已完成看房', CANCELLED: '预约取消' }[p.status],
        )
      return true
    }
    case '/order/notification/list':
      return notices
    case '/order/notification/unread_count':
      return notices.filter((v) => !v.isRead).length
    case '/order/notification/read_all':
      notices.forEach((v) => (v.isRead = 1))
      return true
    case '/order/repair/list':
      return tickets
    case '/order/repair/submit':
      return add(tickets, { ...p, status: 'PENDING' }).id
    case '/order/repair/handle':
      Object.assign(find(tickets), p)
      notify('工单处理进度更新 ' + p.handleRemark)
      return true
    case '/order/rental/list':
      return orders
    case '/order/rental/create': {
      const d = new Date(p.startDate)
      d.setUTCMonth(d.getUTCMonth() + p.leaseMonths)
      return add(orders, {
        ...p,
        orderNo: 'RH' + serial,
        houseTitle: house.title,
        monthlyRent: house.price,
        deposit: house.price,
        totalAmount: house.price * 2,
        endDate: d.toISOString().slice(0, 10),
        status: 'PENDING_PAY',
      })
    }
    case '/order/rental/pay':
    case '/order/rental/terminate':
    case '/order/rental/cancel': {
      const r = find(orders, p.orderId),
        h = find(houses, r.houseId)
      if (route.endsWith('pay')) {
        if (r.status !== 'PENDING_PAY' || h.status !== 'UP') throw Error('订单或房源状态已变化')
        r.status = 'ACTIVE'
        h.status = 'RENTING'
        for (let i = r.leaseMonths - 1; i >= 0; i--) {
          const d = new Date(r.startDate)
          d.setUTCMonth(d.getUTCMonth() + i)
          add(bills, {
            orderId: r.id,
            periodNo: i + 1,
            orderNo: r.orderNo,
            amount: r.monthlyRent,
            dueDate: d.toISOString().slice(0, 10),
            billTitle: r.houseTitle + ' 月租',
            status: i ? 'UNPAID' : 'PAID',
          })
        }
      } else if (route.endsWith('terminate')) {
        r.status = 'TERMINATED'
        h.status = 'UP'
        bills
          .filter((b) => b.orderId === r.id && b.status === 'UNPAID')
          .forEach((b) => (b.status = 'CANCELLED'))
      } else r.status = 'CANCELLED'
      return true
    }
    case '/order/bill/list':
      return bills
    case '/order/bill/pay':
      find(bills, p.billId).status = 'PAID'
      return true
    case '/chat/session/create':
      return sessions.find((s) => eq(s.houseId, p.houseId) && eq(s.userId, p.userId) && eq(s.targetId, p.targetId)) || add(sessions, p)
    case '/chat/session/list':
      return sessions.filter((s) => eq(s.userId, p.userId) || eq(s.targetId, p.userId))
    case '/chat/message/history': {
      const result = page(messages.filter((m) => eq(m.sessionId, p.sessionId)).reverse())
      result.list.reverse()
      return result
    }
    case '/chat/message/read':
      for (const m of messages)
        if (eq(m.sessionId, p.sessionId) && eq(m.receiverId, p.userId) && m.id <= p.lastMessageId) m.isRead = 1
      return true
    case '/chat/message/send':
    case '/chat/nologin/send': {
      const s = find(sessions, p.sessionId)
      s.lastTime = now()
      s.lastMessage = p.content
      const r = { ...p, senderFrom: eq(s.userId, p.senderId) ? 'app' : 'sys', id: serial++, createTime: now() }
      messages.push(r)
      return r
    }
    default:
      throw Error('此操作需要 Java 服务')
  }
}
