import assert from 'node:assert/strict'
import { simulate } from '../../demo/simulation.mjs'

const user = { userId: 21 }
const list = () => simulate('/order/notification/list', user)
const unread = () => simulate('/order/notification/unread_count', user)
const visit = () => simulate('/order/appointment/create', {
  ...user, houseId: 1, appointTime: '2027-01-10T10:00:00',
})

const first = visit()
for (const [id, status, title] of [
  [first, 'CONFIRMED', '看房预约已确认'],
  [first, 'COMPLETED', '已完成看房'],
  [visit(), 'CANCELLED', '看房预约已取消'],
]) {
  simulate('/order/appointment/status', { id, status })
  assert.equal(list()[0].title, title)
  assert.ok(list()[0].content.includes(simulate('/house/nologin/detail', { id: 1 }).title))
  assert.ok(list()[0].content.endsWith('2027-01-10 10:00'))
}
assert.equal(unread(), 3)

for (const [type, status, handleRemark, title] of [
  ['REPAIR', 'PENDING', undefined, '报修工单待处理'],
  ['REPAIR', 'PROCESSING', '已安排上门', '报修工单处理中'],
  ['COMPLAINT', 'RESOLVED', ' 已处理 ', '投诉工单已解决'],
  ['SUGGEST', 'REJECTED', '暂不具备条件', '建议工单已驳回'],
]) {
  const id = simulate('/order/repair/submit', { ...user, type, title: '楼道照明' })
  simulate('/order/repair/handle', { id, status, handleRemark })
  assert.equal(list()[0].title, title)
  assert.equal(list()[0].content, '楼道照明' + (handleRemark ? ' · ' + handleRemark.trim() : ''))
}
assert.equal(unread(), 7)
const titles = list().map((n) => n.title)
simulate('/order/notification/read_all', user)
assert.equal(unread(), 0)
assert.deepEqual(list().map((n) => n.title), titles)
console.log('Appointment and ticket notification titles, content and read status OK')
