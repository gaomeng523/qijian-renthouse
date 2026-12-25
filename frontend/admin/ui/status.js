const tones = {
  PENDING: 'warning',
  PENDING_PAY: 'warning',
  UNPAID: 'warning',
  PROCESSING: 'warning',
  ACTIVE: 'success',
  CONFIRMED: 'success',
  PAID: 'success',
  UP: 'success',
  RESOLVED: 'success',
  COMPLETED: 'info',
  RENTING: 'info',
  CANCELLED: 'neutral',
  TERMINATED: 'neutral',
  DOWN: 'neutral',
  REJECTED: 'danger',
};

export function statusTone(key) {
  return Object.hasOwn(tones, key) ? tones[key] : 'neutral';
}
