const currency = new Intl.NumberFormat('zh-CN', { maximumFractionDigits: 2 });

export function formatAmount(value) {
  if (value == null || value === '' || !Number.isFinite(Number(value))) return value;
  return '¥' + currency.format(value);
}

export function displayLabel(label) {
  return label.replace(/[¥￥]/g, '').trim();
}

export function maskPhone(value) {
  return value == null ? '—' : String(value).replace(/^(\d{3})\d{4}/, '$1****');
}
