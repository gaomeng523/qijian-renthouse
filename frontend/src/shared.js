export const labels = {
  PENDING: '待确认',
  CONFIRMED: '已确认',
  COMPLETED: '已完成',
  CANCELLED: '已取消',
  UP: '已上架',
  DOWN: '已下架',
  RENTING: '出租中',
  ACTIVE: '租赁中',
  PENDING_PAY: '待支付',
  TERMINATED: '已退租',
  PAID: '已支付',
  UNPAID: '未支付',
  PROCESSING: '处理中',
  RESOLVED: '已解决',
  REJECTED: '已驳回',
  REPAIR: '维修',
  COMPLAINT: '投诉',
  SUGGEST: '建议',
}
export const repairTypes = { REPAIR: '报修', COMPLAINT: '投诉', SUGGEST: '建议' }
export const repairStatuses = {
  PENDING: '待处理',
  PROCESSING: labels.PROCESSING,
  RESOLVED: labels.RESOLVED,
  REJECTED: labels.REJECTED,
}
export const dict = {
  rentType: {
    whole: '整租',
    shared: '合租',
    apartment: '公寓',
    individual: '个人房源',
    trouble_free: '省心租',
  },
  roomNum: { one: '1居', two: '2居', three: '3居', four: '4居', more: '4居以上' },
  position: { south: '南', north: '北', east: '东', west: '西' },
  rentTime: { half_year: '半年', one_year: '一年' },
  tags: {
    subway: '近地铁',
    with_elevator: '有电梯',
    residential: '民水民电',
    high_decoration: '精装修',
    central_heating: '集中供暖',
  },
  devices: {
    soft: '沙发',
    washer: '洗衣机',
    heater: '热水器',
    broadband: '宽带',
    icebox: '冰箱',
    hood: '油烟机',
    gas: '燃气灶',
    cook: '可做饭',
    tv: '电视',
  },
}
export function applyDict(map) {
  for (const [k, type] of Object.entries({
    rentType: 'rent_type_list',
    roomNum: 'room_num_list',
    position: 'position_list',
    rentTime: 'rent_time',
    tags: 'room_tag_list',
    devices: 'device_list',
  })) {
    for (const item of map?.[type] || []) dict[k][item.dataKey] = item.value
  }
}
export function query(obj) {
  return Object.entries(obj)
    .filter(([, v]) => v !== undefined && v !== null && v !== '')
    .map(([k, v]) => k + '=' + encodeURIComponent(v))
    .join('&')
}
export const depositOf = (h) => (h?.price === '' ? null : h?.price)

// 接口的到期日为 YYYY-MM-DD，按自然日比较，避免时区转换导致提前逾期。
function isOverdue(bill, today) {
  return bill.status === 'UNPAID' && !!bill.dueDate && bill.dueDate < today
}

export function billSummary(bills, today) {
  let unpaid = 0
  let overdue = 0
  for (const bill of bills) {
    if (bill.status !== 'UNPAID') continue
    unpaid++
    if (isOverdue(bill, today)) overdue++
  }
  return { unpaid, overdue }
}

export function splitBills(bills, today) {
  const pending = bills.filter((bill) => bill.status === 'UNPAID')
  pending.sort((a, b) => a.dueDate.localeCompare(b.dueDate) || a.periodNo - b.periodNo)
  const next = []
  const others = []
  const seen = new Set()
  for (const bill of pending) {
    const key = String(bill.orderId ?? bill.orderNo ?? bill.id)
    const group = seen.has(key) ? others : next
    group.push({ ...bill, overdue: isOverdue(bill, today) })
    seen.add(key)
  }
  for (const bill of bills) {
    if (bill.status !== 'UNPAID') others.push(bill)
  }
  return { next, others }
}

// 从起租日直接推算目标月，月末按目标月最后一天截断。
export function leaseEndDate(start, months) {
  const [year, month, day] = start.split('-').map(Number)
  const target = new Date(0)
  target.setUTCFullYear(year, month + Number(months), 0)
  target.setUTCDate(Math.min(day, target.getUTCDate()))
  return target.toISOString().slice(0, 10)
}

export function display(h) {
  const a = { ...h }
  for (const k of ['rentType', 'roomNum', 'position', 'rentTime'])
    a[k + 'Name'] = a[k + 'Name'] || dict[k][h[k]] || ''
  a.tagNames = h.tagNames?.length ? h.tagNames : (h.tags || []).map((t) => dict.tags[t] || t)
  a.deviceNames = h.deviceNames?.length
    ? h.deviceNames
    : (h.devices || []).map((t) => dict.devices[t] || t)
  return a
}
export function formatTime(value) {
  if (typeof value !== 'string') return value
  const match = value.match(/^(?:(\d{4}-\d{2}-\d{2})[ T])?(\d{2}:\d{2})(?::\d{2}(?:\.\d+)?)?(?:Z|[+-]\d{2}:?\d{2})?$/)
  if (!match) return value
  const [, date, time] = match
  return date ? date + ' ' + time : time
}
export function peer(session, from) {
  return from === 'app'
    ? { id: session.targetId, name: session.targetName, unread: session.unreadUser }
    : { id: session.userId, name: session.userName, unread: session.unreadTarget }
}
