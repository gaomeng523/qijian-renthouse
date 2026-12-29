import { createAiDemo } from './ai-demo.mjs'
import { formatTime, repairStatuses, repairTypes } from '../src/shared.js'
// Local, non-persistent data for reviewing both clients together.
const tenant = { userId: 21, nickName: '沈一航', phoneNumber: '13800000001' },
  admin = { userId: 10, nickName: '林悦' }
let serial = 100
const now = () => new Date(Date.now() + 8 * 3600000).toISOString().slice(0, 19).replace('T', ' ')
// 每一期都从原始起租日计算，短月取当月最后一天。
function plusMonths(ymd, count) {
  const [year, month, day] = ymd.split('-').map(Number)
  const target = new Date(0)
  target.setUTCFullYear(year, month + Number(count), 0)
  target.setUTCDate(Math.min(day, target.getUTCDate()))
  return target.toISOString().slice(0, 10)
}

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
  createTime: '2026-01-' + String(i + 1).padStart(2, '0') + ' 09:00:00',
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
  // 杭州演示点位，仅供本地地图交互预览。
  latitude: [30.232, 30.269, 30.211, 30.254, 30.284, 30.224, 30.275, 30.247][i],
  longitude: [120.177, 120.121, 120.199, 120.208, 120.151, 120.155, 120.193, 120.135][i],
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
function enrichSnapshot(row) {
  const house = houses.find((h) => eq(h.id, row.houseId))
  if (!house) return { ...row }
  const { cityName, regionName, communityName, area, roomNum, rentType } = house
  return {
    ...row, cityName, regionName, communityName, area, roomNum, rentType,
    currentPrice: house.price,
    currentStatus: house.status,
  }
}

const appointmentTitles = {
  CONFIRMED: '看房预约已确认',
  COMPLETED: '已完成看房',
  CANCELLED: '看房预约已取消',
}
function notify(title, content) {
  notices.unshift({ id: serial++, title, content, createTime: now(), isRead: 0 })
}
// 用同一套订单与房源状态演示“解读我的当前租约”。
const leased = houses[houses.length - 1]
simulate('/order/rental/create', {
  tenantId: tenant.userId,
  tenantName: tenant.nickName,
  tenantPhone: tenant.phoneNumber,
  houseId: leased.id,
  startDate: now().slice(0, 10),
  leaseMonths: 12,
  contractRemark: '按月支付，押金退还前双方核对水电表底数与维修清单。',
}).status = 'ACTIVE'
leased.status = 'RENTING'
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
      if (p.sortBy === 'newest') a.sort((a, b) => b.id - a.id)
      if (p.sortBy === 'area_desc') a.sort((a, b) => b.area - a.area)
      if (p.sortBy === 'price_asc') a.sort((a, b) => a.price - b.price)
      if (p.sortBy === 'price_desc') a.sort((a, b) => b.price - a.price)
      return page(a)
    }
    case '/house/nologin/detail':
      if (!house || !['UP', 'RENTING'].includes(house.status)) throw Error('房源已下架或不可见')
      return house
    case '/house/admin/detail':
      if (!house) throw Error('房源不存在')
      return house
    case '/house/admin/status':
      house.status = p.status
      return true
    case '/house/add_or_edit':
      return house ? Object.assign(house, p).id : add(houses, p).id
    case '/order/favorite/list':
      return favorites.map(enrichSnapshot)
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
      return history.map(enrichSnapshot)
    case '/order/history/clear':
      history.length = 0
      return true
    case '/order/appointment/list':
      return visits.filter((v) => !p.userId || eq(v.userId, p.userId))
    case '/order/appointment/create':
      if (!house || house.status !== 'UP') throw Error('当前房源暂不可预约或签约')
      return add(visits, { ...p, houseTitle: house.title, status: 'PENDING' }).id
    case '/order/appointment/status': {
      const r = find(visits)
      r.status = p.status
      if (eq(r.userId, tenant.userId))
        notify(
          appointmentTitles[r.status] || '看房预约状态更新',
          [r.houseTitle, formatTime(r.appointTime)].filter(Boolean).join(' · '),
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
    case '/order/repair/handle': {
      const ticket = Object.assign(find(tickets), p)
      const type = repairTypes[ticket.type] || '服务'
      const status = repairStatuses[ticket.status] || '进度更新'
      notify(type + '工单' + status, [ticket.title, p.handleRemark?.trim()].filter(Boolean).join(' · '))
      return true
    }
    case '/order/rental/list':
      return orders
    case '/order/rental/create': {
      if (!house || house.status !== 'UP') throw Error('当前房源暂不可预约或签约')
      return add(orders, {
        ...p,
        orderNo: 'RH' + serial,
        houseTitle: house.title,
        monthlyRent: house.price,
        deposit: house.price,
        totalAmount: house.price * 2,
        endDate: plusMonths(p.startDate, p.leaseMonths),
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
        const paidAt = now()
        r.status = 'ACTIVE'
        r.payTime = paidAt
        h.status = 'RENTING'
        for (let i = r.leaseMonths - 1; i >= 0; i--) {
          add(bills, {
            orderId: r.id,
            orderNo: r.orderNo,
            houseId: r.houseId,
            tenantId: r.tenantId,
            periodNo: i + 1,
            amount: i === 0 ? r.totalAmount : r.monthlyRent,
            dueDate: plusMonths(r.startDate, i),
            billTitle: i === 0 ? `第1期租金（含押金${r.deposit}元）` : `第${i + 1}期租金`,
            status: i === 0 ? 'PAID' : 'UNPAID',
            ...(i === 0 ? { payTime: paidAt } : {}),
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
