import http from 'node:http'
import { createCipheriv } from 'node:crypto'
export async function gateway(req, res) {
  try {
    const url = new URL(process.env.GATEWAY || 'http://127.0.0.1:18080')
    const headers = { 'content-type': req.headers['content-type'] || 'application/json' }
    if (req.headers.authorization) headers.authorization = req.headers.authorization
    if (req.headers.accept) headers.accept = req.headers.accept
    let body
    if (req.url === '/admin/sys_user/login/password' && req.method === 'POST') {
      const chunks = []
      for await (const chunk of req) chunks.push(chunk)
      const data = JSON.parse(Buffer.concat(chunks))
      const key = process.env.ADMIN_AES_KEY
      if (!key) throw Error('启动前请设置 ADMIN_AES_KEY，与后端 AESUtil 一致')
      const cipher = createCipheriv('aes-128-ecb', Buffer.from(key), null)
      data.password = Buffer.concat([cipher.update(data.password, 'utf8'), cipher.final()]).toString(
        'hex',
      )
      body = JSON.stringify(data)
    }
    const client = http.request(
      {
        hostname: url.hostname,
        port: url.port,
        path: req.url,
        method: req.method,
        headers,
        timeout: req.url.startsWith('/ai/') ? 180000 : 15000,
      },
      (up) => {
        const stream = up.headers['content-type']?.includes('text/event-stream')
        res.writeHead(up.statusCode, {
          ...(stream && {
            'Cache-Control': 'no-cache',
            'X-Accel-Buffering': 'no',
            Connection: 'keep-alive',
          }),
          'Content-Type': up.headers['content-type'] || 'application/json',
        })
        if (stream) res.flushHeaders?.()
        up.on('error', () => res.destroy())
        up.pipe(res)
      },
    )
    res.on('close', () => client.destroy())
    client.on('timeout', () => client.destroy())
    client.on('error', () => fail('无法连接 Java 网关，请检查服务'))
    if (body) client.end(body)
    else req.pipe(client)
  } catch (e) {
    fail(e.message.startsWith('启动前') ? e.message : '请求参数或网关配置错误')
  }
  function fail(msg) {
    if (res.headersSent) return res.destroy()
    res.writeHead(502, { 'Content-Type': 'application/json' })
    res.end(JSON.stringify({ code: 502, msg }))
  }
}
