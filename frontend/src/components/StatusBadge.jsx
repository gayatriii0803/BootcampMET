const STATUS_CLASS = {
  AVAILABLE: 'badge-success',
  FULL: 'badge-warning',
  BLOCKED: 'badge-danger',
  BOOKED: 'badge-brand',
  CHECKED_IN: 'badge-brand',
  WAITING: 'badge-warning',
  SERVING: 'badge-success',
  IN_PROGRESS: 'badge-warning',
  COMPLETED: 'badge-success',
  CANCELLED: 'badge-danger',
  NO_SHOW: 'badge-danger',
  NOTIFIED: 'badge-success',
  EXPIRED: 'badge-danger',
  SUCCESS: 'badge-success',
  PENDING: 'badge-warning',
  FAILED: 'badge-danger',
  REFUNDED: 'badge-brand',
  UNPAID: 'badge-warning',
};

export default function StatusBadge({ status }) {
  const cls = STATUS_CLASS[status] || 'badge-brand';
  return <span className={`badge ${cls}`}>{status?.replace('_', ' ')}</span>;
}
