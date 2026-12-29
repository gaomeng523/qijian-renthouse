import http from 'node:http'
import path from 'node:path'
import { readFile } from 'node:fs/promises'
import { fileURLToPath } from 'node:url'
import { gateway } from './gateway.mjs'
const demo = process.argv.includes('--demo')
const simulate = demo ? (await import('./simulation.mjs')).simulate : null
const port = Number(process.env.PORT || (demo ? 5188 : 5189))
const root = fileURLToPath(new URL('../', import.meta.url))
const mime = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'application/javascript',
  '.css': 'text/css',
  '.json': 'application/json',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.svg': 'image/svg+xml',
  '.woff2': 'font/woff2',
}
http
  .createServer(async (req, res) => {
    const url = new URL(req.url, 'http://localhost')
    function json(data) {
      res.setHeader('Content-Type', 'application/json')
      res.end(JSON.stringify(data))
    }
    try {
      if (url.pathname === '/favicon.ico') {
        res.setHeader('Content-Type', 'image/png')
        return res.end(await readFile(path.join(root, 'src/static/0s.png')))
      }
      if (url.pathname === '/mode.json') return json({ demo })
      if (url.pathname.startsWith('/api/')) {
        req.url = req.url.slice(4)
        if (!demo) return gateway(req, res)
        const chunks = []
        for await (const chunk of req) chunks.push(chunk)
        if (req.headers['content-type']?.includes('multipart'))
          throw Error('演示环境请填写图片地址，上传需要文件服务')
        const data = await simulate(url.pathname.slice(4), {
          ...Object.fromEntries(url.searchParams),
          ...(chunks.length ? JSON.parse(Buffer.concat(chunks)) : {}),
        }, req, res)
        if (res.headersSent) return
        return json({ code: 200000, data })
      }
      let file = url.pathname
      if (demo && file.startsWith('/m/photos/')) file = file.slice(2)
      if (file === '/preview') {
        res.setHeader('Content-Type', 'text/html; charset=utf-8')
        return res.end(
          `<!doctype html><html lang="zh-CN"><meta name="viewport" content="width=device-width,initial-scale=1">
          <title>栖间 · 租客端</title>
          <style>
            body{margin:0;display:grid;place-items:center;height:100dvh;background:
              radial-gradient(ellipse at 82% 85%,#ffefd9,transparent 48%),
              radial-gradient(ellipse at 12% 0,#c7eee2,transparent 60%),#f3f7f5}
            main{padding:10px;background:#172622;border-radius:50px;
              border:2px solid #81938c;box-shadow:inset 0 0 0 2px #344640,0 35px 72px -20px #112d285e,0 10px 22px #21403622}
            div{overflow:hidden;border-radius:38px;background:#fffefa}
            div:before{display:block;content:"";width:68px;height:6px;background:#162322;border-radius:20px;margin:10px auto 4px}
            iframe{display:block;width:390px;height:min(844px,calc(100dvh - 82px));border:0}
            @media(max-width:434px){main,div{padding:0;border:none;border-radius:0;box-shadow:none}div:before{display:none}iframe{width:100vw;height:100dvh}}
          </style>
          <main><div><iframe title="栖间租客端" src="/m/"></iframe></div></main></html>`,
        )
      }
      if (file === '/m') {
        res.writeHead(302, { Location: '/m/' })
        return res.end()
      }
      if (file.endsWith('/')) file += 'index.html'
      const dir = file.startsWith('/m/')
        ? 'dist/build/h5'
        : demo && file.startsWith('/photos/')
          ? 'photos'
          : 'dist/admin'
      if (dir !== 'dist/admin') file = file.slice(file.indexOf('/', 1))
      if (!/^\/[a-zA-Z0-9_./-]+$/.test(file) || file.includes('..')) throw Error()
      const body = await readFile(path.join(root, dir, file))
      res.setHeader('Cache-Control', 'no-cache')
      res.setHeader('Content-Type', mime[path.extname(file)] || 'application/octet-stream')
      res.end(body)
    } catch (e) {
      if (res.headersSent) return res.destroy()
      if (e.status) res.statusCode = e.status
      if (url.pathname.startsWith('/api/')) json({ code: e.status ? e.status * 1000 + 4 : 500001, msg: e.message })
      else {
        res.statusCode = 404
        res.end('Not found')
      }
    }
  })
  .listen(port, '127.0.0.1', () =>
    console.log(
      (demo ? '本地演示' : '网关模式') +
        '  http://127.0.0.1:' +
        port +
        '/  http://127.0.0.1:' +
        port +
        '/m/',
    ),
  )
