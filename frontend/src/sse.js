// 微信部分基础库没有 TextDecoder，仅在完整 UTF-8 字符边界解码。
export function byteReader() {
  let tail = []
  return (buffer) => {
    const bytes = tail.concat(Array.from(new Uint8Array(buffer)))
    let i = bytes.length - 1
    while (i >= 0 && (bytes[i] & 192) === 128) i--
    const width = bytes[i] >= 240 ? 4 : bytes[i] >= 224 ? 3 : bytes[i] >= 192 ? 2 : 1
    tail = i >= 0 && i + width > bytes.length ? bytes.splice(i) : []
    return decodeURIComponent(bytes.map((b) => '%' + b.toString(16).padStart(2, '0')).join(''))
  }
}
export function frames(emit) {
  let pending = '',
    ended = false
  return (chunk, final = false) => {
    if (ended) return
    pending += chunk
    const parts = pending.split(/\r?\n\r?\n/)
    pending = parts.pop()
    for (const part of parts) {
      let name = ''
      const data = []
      for (const line of part.split(/\r?\n/)) {
        if (line.startsWith('event:')) name = line.slice(6).trim()
        if (line.startsWith('data:')) data.push(line.slice(5).trimStart())
      }
      if (!name || !data.length) continue
      emit(name, JSON.parse(data.join('\n')))
      if (name === 'done' || name === 'error') {
        ended = true
        return
      }
    }
    if (final) {
      if (pending.trim().startsWith('{')) throw Error(JSON.parse(pending).msg || '服务暂不可用')
      throw Error('连接中断，请查看历史消息')
    }
  }
}
