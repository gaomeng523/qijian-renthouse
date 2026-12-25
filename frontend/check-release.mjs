import { existsSync, readdirSync, readFileSync } from 'node:fs'
import { join, resolve } from 'node:path'

const root = resolve(process.env.UNI_OUTPUT_DIR || 'dist/build/mp-weixin')
const config = join(root, 'project.config.json')
if (!existsSync(config) || !existsSync(join(root, 'api.js'))) {
  throw Error(`小程序构建产物不完整，请先执行 npm run build:wx（${root}）`)
}

const errors = []
if (!JSON.parse(readFileSync(config, 'utf8')).appid?.trim()) {
  errors.push('project.config.json 缺少 AppID')
}
function scan(dir) {
  for (const entry of readdirSync(dir, { withFileTypes: true })) {
    const file = join(dir, entry.name)
    if (entry.isDirectory()) scan(file)
    else if (entry.isFile()) {
      const hits = readFileSync(file, 'utf8').match(/127\.0\.0\.1|localhost|touristappid/gi)
      if (hits) errors.push(`${file} 含 ${[...new Set(hits)].join('、')}`)
    }
  }
}
scan(root)
if (errors.length) {
  console.error(errors.join('\n'))
  process.exitCode = 1
} else {
  console.log(`小程序发布配置检查通过（${root}）`)
}
