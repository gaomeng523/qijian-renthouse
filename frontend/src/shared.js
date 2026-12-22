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
export function peer(session, from) {
  return from === 'app'
    ? { id: session.targetId, name: session.targetName, unread: session.unreadUser }
    : { id: session.userId, name: session.userName, unread: session.unreadTarget }
}
