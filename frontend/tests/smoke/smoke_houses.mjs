import assert from 'node:assert/strict'
import { simulate } from '../../demo/simulation.mjs'

const list = (sortBy) => simulate('/portal/home/nologin/houses', { pageSize: 20, sortBy }).list
const detail = (id) => simulate('/house/nologin/detail', { id })
const adminDetail = (id) => simulate('/house/admin/detail', { id })
assert.equal(simulate('/order/notification/unread_count', { userId: 21 }), 0)
assert.equal(list('')[0].communityName, '春江花月')
assert.deepEqual(list('newest').map((h) => h.id), [7, 6, 5, 4, 3, 2, 1])
assert.notDeepEqual(list('newest'), list('price_desc'))
assert.equal(list('')[0].id, 1)
assert.equal(detail(8).status, 'RENTING')
assert.equal(adminDetail(8).status, 'RENTING')

const houseId = 1
const original = detail(houseId).price
simulate('/order/favorite/toggle', { houseId })
simulate('/order/history/record', { houseId })
simulate('/house/add_or_edit', { id: houseId, price: original + 100 })
simulate('/house/admin/status', { id: houseId, status: 'DOWN' })
for (const route of ['/order/favorite/list', '/order/history/list']) {
  const [row] = simulate(route, {})
  assert.equal(row.housePrice, original)
  assert.equal(row.currentPrice, original + 100)
  assert.equal(row.currentStatus, 'DOWN')
}
assert.equal(adminDetail(1).status, 'DOWN')
assert.throws(() => adminDetail(999), /房源不存在/)
for (const id of [1, 999]) assert.throws(() => detail(id), /房源已下架或不可见/)
for (const id of [1, 8, 999]) {
  for (const route of ['/order/appointment/create', '/order/rental/create']) {
    assert.throws(() => simulate(route, { houseId: id }), /当前房源暂不可预约或签约/)
  }
}
console.log('House visibility, creation guards, snapshot prices and sorting OK')
