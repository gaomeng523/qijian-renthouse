import assert from 'node:assert/strict'
import http from 'node:http'
import { once } from 'node:events'
import { gateway } from '../../demo/gateway.mjs'
import { byteReader, frames } from '../../src/sse.js'

const message =
  'event: delta\r\ndata: {"content":\r\ndata: "栖间🔴"}\r\n\r\nevent: done\ndata: {}\n\n'
const encoded = new TextEncoder().encode(message)
for (let size = 1; size <= encoded.length; size++) {
  const seen = [],
    decode = byteReader(),
    read = frames((name, data) => seen.push([name, data]))
  for (let i = 0; i < encoded.length; i += size) read(decode(encoded.slice(i, i + size).buffer))
  read('', true)
  assert.deepEqual(seen, [
    ['delta', { content: '栖间🔴' }],
    ['done', {}],
  ])
}
assert.throws(() => frames(() => {})('event: delta\ndata: {}', true), /连接中断/)
console.log('UTF-8, multi-line data, CRLF, split packets, truncated stream OK')

// 网关必须先返回响应头和首帧，上游才会释放结束帧。
const accept = 'text/event-stream, application/json'
let stream
const upstream = http.createServer((req, res) => {
  assert.equal(req.url, '/ai/nologin/chat/stream')
  assert.equal(req.method, 'POST')
  assert.equal(req.headers.accept, accept)
  assert.equal(req.headers.authorization, 'Bearer local-demo')
  stream = res
  res.writeHead(200, { 'Content-Type': 'text/event-stream' })
  res.flushHeaders()
})
const proxy = http.createServer(gateway)
async function start(server) {
  server.listen(0, '127.0.0.1')
  await once(server, 'listening')
  return 'http://127.0.0.1:' + server.address().port
}
try {
  process.env.GATEWAY = await start(upstream)
  const url = await start(proxy)
  const response = await fetch(url + '/ai/nologin/chat/stream', {
    method: 'POST',
    body: '{}',
    headers: { accept, Authorization: 'Bearer local-demo' },
    signal: AbortSignal.timeout(5000),
  })
  assert.equal(response.headers.get('x-accel-buffering'), 'no')
  assert.equal(response.headers.get('cache-control'), 'no-cache')
  assert.equal(response.headers.get('connection'), 'keep-alive')
  const reader = response.body.getReader()
  stream.write('event: meta\ndata: {}\n\n')
  assert.match(new TextDecoder().decode((await reader.read()).value), /meta/)
  stream.end('event: done\ndata: {}\n\n')
  assert.match(new TextDecoder().decode((await reader.read()).value), /done/)
  console.log('Gateway path, authorization, Accept, flushed headers and incremental events OK')
} finally {
  proxy.close()
  upstream.close()
}
