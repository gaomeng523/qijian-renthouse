import { base, me, setMe } from './api'

import { byteReader, frames } from './sse'

export function requestStream(path, body, emit) {
  const token = me().token,
    url = base + path
  const headers = {
    'Content-Type': 'application/json',
    Accept: 'text/event-stream, application/json',
    ...(token ? { Authorization: 'Bearer ' + token } : {}),
  }
  const read = frames(emit)
  function expired() {
    if (token && me().token === token) setMe(null)
    return Error('请重新登录')
  }
  // #ifdef H5
  const controller = new AbortController()
  const promise = (async () => {
    const response = await fetch(url, {
      method: 'POST',
      body: JSON.stringify(body),
      headers,
      signal: controller.signal,
    })
    if (response.status === 401) throw expired()
    if (!response.ok || !response.headers.get('content-type')?.includes('text/event-stream')) {
      const r = await response.json()
      if (String(r.code).startsWith('401')) throw expired()
      throw Error(r.msg || '服务暂不可用')
    }
    const reader = response.body.getReader(),
      decoder = new TextDecoder('utf-8')
    try {
      while (true) {
        const { value, done } = await reader.read()
        read(decoder.decode(value, { stream: !done }), done)
        if (done) break
      }
    } finally {
      if (!controller.signal.aborted) await reader.cancel().catch(() => {})
      reader.releaseLock()
    }
  })()
  return { promise, abort: () => controller.abort() }
  // #endif
  // #ifdef MP-WEIXIN
  let handle,
    received = false
  const decode = byteReader()
  const result = new Promise((resolve, reject) => {
    handle = uni.request({
      url,
      method: 'POST',
      data: body,
      header: headers,
      timeout: 180000,
      enableChunked: true,
      responseType: 'arraybuffer',
      dataType: 'text',
      success(r) {
        try {
          if (r.statusCode === 401) throw expired()
          read(received ? '' : typeof r.data === 'string' ? r.data : decode(r.data), true)
          resolve()
        } catch (e) {
          reject(e)
        }
      },
      fail() {
        reject(Error('连接中断，请检查网络'))
      },
    })
    handle.onChunkReceived?.(({ data }) => {
      try {
        received = true
        read(decode(data))
      } catch (e) {
        reject(e)
        handle.abort()
      }
    })
  })
  return { promise: result, abort: () => handle.abort() }
  // #endif
}
