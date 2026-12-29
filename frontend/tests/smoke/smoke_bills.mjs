import assert from 'node:assert/strict'
import { simulate } from '../../demo/simulation.mjs'
import { billSummary, splitBills } from '../../src/shared.js'

const today = '2026-12-24'
const bills = [
  { id: 1, orderId: 10, periodNo: 3, dueDate: '2027-01-20', status: 'UNPAID' },
  { id: 2, orderId: 20, periodNo: 1, dueDate: today, status: 'UNPAID' },
  { id: 3, orderId: 10, periodNo: 2, dueDate: '2026-12-20', status: 'UNPAID' },
  { id: 4, orderId: 30, periodNo: 1, dueDate: '2026-12-01', status: 'CANCELLED' },
  { id: 5, orderId: 10, periodNo: 1, dueDate: '2026-11-20', status: 'UNPAID' },
  { id: 6, orderId: 20, periodNo: 2, dueDate: '2027-01-24', status: 'PAID' },
  { id: 7, orderId: 40, periodNo: 1, dueDate: '2026-12-27', status: 'UNPAID' },
]
const ids = (list) => list.map((bill) => bill.id)
const { next, others } = splitBills(bills, today)
assert.deepEqual(billSummary(bills, today), { unpaid: 5, overdue: 2 })
assert.deepEqual(ids(next), [5, 2, 7])
assert.deepEqual(ids(others), [3, 1, 4, 6])
assert.deepEqual(next.map((bill) => bill.overdue), [true, false, false])
assert.equal(others[0].overdue, true)
assert.deepEqual(ids(bills), [1, 2, 3, 4, 5, 6, 7])
bills[4].status = 'PAID'
assert.deepEqual(billSummary(bills, today), { unpaid: 4, overdue: 1 })
assert.deepEqual(ids(splitBills(bills, today).next), [3, 2, 7])
const settled = bills.filter((bill) => bill.status !== 'UNPAID')
assert.deepEqual(billSummary(settled, today), { unpaid: 0, overdue: 0 })
assert.deepEqual(billSummary([], today), { unpaid: 0, overdue: 0 })
assert.deepEqual(splitBills(settled, today), { next: [], others: settled })
assert.deepEqual(splitBills([], today), { next: [], others: [] })
function payLease(houseId, startDate, leaseMonths) {
  const order = simulate('/order/rental/create', { houseId, tenantId: 21, startDate, leaseMonths })
  simulate('/order/rental/pay', { orderId: order.id })
  const rows = simulate('/order/bill/list', {}).filter((b) => b.orderId === order.id)
  assert.equal(rows.length, leaseMonths)
  assert.ok(order.payTime)
  assert.equal(rows[0].payTime, order.payTime)
  assert.equal(rows[0].amount, order.totalAmount)
  assert.equal(rows[0].amount, order.monthlyRent + order.deposit)
  assert.equal(rows[0].billTitle, `第1期租金（含押金${order.deposit}元）`)
  for (const [i, row] of rows.entries()) {
    assert.equal(row.houseId, houseId)
    assert.equal(row.tenantId, 21)
    assert.equal(row.orderNo, order.orderNo)
    assert.equal(row.periodNo, i + 1)
    assert.equal(row.status, i === 0 ? 'PAID' : 'UNPAID')
    if (i > 0) {
      assert.equal(row.amount, order.monthlyRent)
      assert.equal(row.billTitle, `第${i + 1}期租金`)
      assert.equal(row.payTime, undefined)
    }
  }
  return { order, dates: rows.map((row) => row.dueDate) }
}

const regular = payLease(1, '2026-01-31', 4)
assert.deepEqual(regular.dates, ['2026-01-31', '2026-02-28', '2026-03-31', '2026-04-30'])
const leap = payLease(2, '2028-01-31', 3)
assert.equal(leap.dates[1], '2028-02-29')
assert.equal(leap.order.endDate, '2028-04-30')
console.log('Deposit, period amounts, payment metadata and month-end dates OK')
console.log('Bill grouping, due dates, overdue priority, payment refresh and empty state OK')
