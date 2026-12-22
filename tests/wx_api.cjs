// Run the compiled mini-program request wrapper against the temporary Java gateway.
// Only the WeChat transport and local storage are supplied by Node.
const assert = require('node:assert/strict')
const fs = require('node:fs')
const { token, userId, sessionId, houseId } = JSON.parse(fs.readFileSync(0, 'utf8'))
const vendor = require.resolve('../frontend/dist/build/mp-weixin/common/vendor.js')
const index = {
  getStorageSync(key) {
    assert.equal(key, 'tenant')
    return { token, userId }
  },
  async request(options) {
    const url = new URL(options.url)
    assert.equal(url.origin, 'http://127.0.0.1:18080')
    url.port = '28080'
    const response = await fetch(url, {
      method: options.method,
      headers: { ...options.header, 'Content-Type': 'application/json' },
      body: JSON.stringify(options.data),
      redirect: 'error',
      signal: AbortSignal.timeout(options.timeout),
    })
    options.success({ statusCode: response.status, data: await response.json() })
  },
}
require.cache[vendor] = { loaded: true, exports: { index } }
const { api } = require('../frontend/dist/build/mp-weixin/api.js')
async function run() {
  const page = await api('/portal/home/nologin/houses', { pageNo: 1, pageSize: 1 })
  assert.equal(page.list.length, 1)
  const info = await api('/portal/user/login_info/get')
  assert.equal(info.userId, userId)
  const sessions = await api('/chat/session/list?userId=' + userId)
  assert.ok(sessions.some((s) => s.id === sessionId && s.houseId === houseId))
  const history = await api('/chat/message/history?sessionId=' + sessionId)
  assert.deepEqual(history.list.map((m) => m.senderFrom), ['app', 'sys'])
}
run().catch((e) => {
  console.error(e.message)
  process.exitCode = 1
})
