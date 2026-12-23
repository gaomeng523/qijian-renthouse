export async function api(path, data, method = data ? 'POST' : 'GET') {
  const res = await fetch('/api' + path, {
    method,
    headers: {
      ...(data instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
      ...(sessionStorage.token ? { Authorization: 'Bearer ' + sessionStorage.token } : {}),
    },
    body: data instanceof FormData ? data : JSON.stringify(data),
    signal: AbortSignal.timeout(path.startsWith('/ai/') ? 180000 : 20000),
  })
  const r = await res.json()
  if (res.status === 401 || String(r.code).startsWith('401')) {
    sessionStorage.removeItem('token')
    window.dispatchEvent(new Event('expired'))
  }
  if (!res.ok || r.code !== 200000) throw Error(r.msg || '请求未成功')
  return r.data
}
