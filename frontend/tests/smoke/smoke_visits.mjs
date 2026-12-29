import assert from 'node:assert/strict'
import { listVisits, visitTime } from '../../src/visits.js'

const now = visitTime('2026-12-24 10:30:00')
const rows = [
  ['CONFIRMED', '2026-12-27T15:00:00'],
  ['CANCELLED', '2026-12-26 16:00:00'],
  ['PENDING', '2026-12-24 09:00:00'],
  ['COMPLETED', '2026-12-23T10:00:00'],
  ['PENDING', '2026-12-24 11:00:00'],
  ['CONFIRMED', '2026-12-24T10:29:59'],
].map(([status, appointTime], id) => ({ id, status, appointTime }))
const all = listVisits(rows, 'all', now)
const ids = (list) => list.map((r) => r.id)
assert.deepEqual(ids(all), [4, 0, 1, 5, 2, 3])
assert.deepEqual(ids(all.filter((r) => r.upcoming)), [4, 0])
assert.deepEqual(ids(all.filter((r) => r.expired)), [5, 2])
assert.deepEqual(ids(all.filter((r) => r.cancellable)), [4, 0, 5, 2])
assert.deepEqual(ids(listVisits(rows, 'PENDING', now)), [4, 2])
assert.deepEqual(ids(listVisits(rows, 'CONFIRMED', now)), [0, 5])
assert.deepEqual(ids(listVisits(rows, 'COMPLETED', now)), [3])
assert.deepEqual(ids(listVisits(rows, 'CANCELLED', now)), [1])
assert.deepEqual(ids(rows), [0, 1, 2, 3, 4, 5])
assert.deepEqual(listVisits([], 'all', now), [])
assert.equal(visitTime('2026-12-24T10:30:00'), now)
console.log('Visit ordering, filters, elapsed times and cancellation eligibility OK')
