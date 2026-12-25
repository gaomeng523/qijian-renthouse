// 接口返回当地看房时间，兼容空格和 ISO 分隔符，避免 iOS 解析空格日期失败。
export function visitTime(value) {
  return typeof value === 'string' ? Date.parse(value.replace(' ', 'T')) : NaN
}

export function canCancelVisit(status) {
  return status === 'PENDING' || status === 'CONFIRMED'
}

export function listVisits(rows, status, now) {
  return rows
    .filter((row) => status === 'all' || row.status === status)
    .map((row) => {
      const time = visitTime(row.appointTime)
      const cancellable = canCancelVisit(row.status)
      return {
        ...row,
        time,
        cancellable,
        upcoming: cancellable && time >= now,
        expired: cancellable && time < now,
      }
    })
    .sort((a, b) => {
      if (a.upcoming !== b.upcoming) return a.upcoming ? -1 : 1
      if (a.upcoming) return a.time - b.time
      return (b.time || 0) - (a.time || 0)
    })
}
