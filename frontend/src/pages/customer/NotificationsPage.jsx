import { useEffect, useState } from 'react';
import {
  Bell,
  CheckCheck,
  CheckCircle2,
  Clock,
  Sparkles,
  XCircle,
  AlertCircle,
} from 'lucide-react';
import DashboardLayout from '../../components/DashboardLayout';
import StatusBadge from '../../components/StatusBadge';
import EmptyState from '../../components/EmptyState';
import DigitalPassModal from '../../components/DigitalPassModal';
import {
  adminNavItems,
  customerNavItems,
  providerNavItems,
} from '../../components/navConfig';
import { useAuth } from '../../context/AuthContext';
import {
  getMyNotificationsApi,
  markAllNotificationsReadApi,
  markNotificationReadApi,
} from '../../api/notificationApi';
import {
  acceptWaitlistOfferApi,
  cancelWaitlistApi,
  getMyWaitlistApi,
  rejectWaitlistOfferApi,
} from '../../api/waitlistApi';

export default function NotificationsPage() {
  const { user } = useAuth();
  const [notifications, setNotifications] = useState([]);
  const [waitlist, setWaitlist] = useState([]);
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState(null);
  const [claimedPass, setClaimedPass] = useState(null);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const navItems =
    user?.role === 'PROVIDER'
      ? providerNavItems
      : user?.role === 'ADMIN'
      ? adminNavItems
      : customerNavItems;

  const loadAll = async () => {
    setLoading(true);
    setError('');
    try {
      const notifRes = await getMyNotificationsApi();
      setNotifications(notifRes.data || []);

      if (user?.role === 'CUSTOMER') {
        const waitRes = await getMyWaitlistApi();
        setWaitlist(waitRes.data || []);
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load notifications');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAll();
  }, [user?.role]);

  const handleMarkRead = async (id) => {
    try {
      await markNotificationReadApi(id);
      setNotifications((prev) =>
        prev.map((n) => (n.id === id ? { ...n, isRead: true } : n))
      );
    } catch (err) {
      setError(err.response?.data?.message || 'Could not update notification');
    }
  };

  const handleMarkAllRead = async () => {
    try {
      await markAllNotificationsReadApi();
      setNotifications((prev) => prev.map((n) => ({ ...n, isRead: true })));
      setSuccess('All notifications marked as read');
    } catch (err) {
      setError(err.response?.data?.message || 'Could not mark notifications read');
    }
  };

  const handleAcceptOffer = async (id) => {
    setBusyId(id);
    setError('');
    setSuccess('');
    try {
      const res = await acceptWaitlistOfferApi(id);
      setSuccess(`Slot claimed and appointment confirmed! Ref: ${res.data.bookingReference}`);
      setClaimedPass(res.data);
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Could not accept waitlist offer');
      await loadAll();
    } finally {
      setBusyId(null);
    }
  };

  const handleRejectOffer = async (id) => {
    setBusyId(id);
    setError('');
    setSuccess('');
    try {
      await rejectWaitlistOfferApi(id);
      setSuccess('Offer declined and passed to the next waiting customer.');
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Could not reject waitlist offer');
    } finally {
      setBusyId(null);
    }
  };

  const handleCancelWaitlist = async (id) => {
    setBusyId(id);
    try {
      await cancelWaitlistApi(id);
      setSuccess('Removed from waiting list');
      const waitRes = await getMyWaitlistApi();
      setWaitlist(waitRes.data || []);
    } catch (err) {
      setError(err.response?.data?.message || 'Could not cancel waitlist entry');
    } finally {
      setBusyId(null);
    }
  };

  const unreadCount = notifications.filter((n) => !n.isRead).length;

  return (
    <DashboardLayout
      title="Notifications & Smart Waitlist"
      subtitle="Booking confirmations, timed waitlist offers, leave alerts, and live reminders"
      navItems={navItems}
    >
      {success && (
        <div className="alert alert-success">
          <CheckCircle2 size={16} />
          <span>{success}</span>
        </div>
      )}
      {error && (
        <div className="alert alert-danger">
          <AlertCircle size={16} />
          <span>{error}</span>
        </div>
      )}

      {user?.role === 'CUSTOMER' && (
        <div className="card" style={{ marginBottom: '20px' }}>
          <div className="table-header-bar">
            <div>
              <h3>
                <Sparkles size={16} style={{ verticalAlign: 'middle', marginRight: '6px' }} />
                My Smart Waiting List & Timed Offers ({waitlist.length})
              </h3>
              <p className="text-muted">
                When an appointment cancels, the next eligible customer receives a 10-minute timed offer to claim or decline.
              </p>
            </div>
          </div>

          {waitlist.length === 0 ? (
            <p className="text-muted" style={{ marginTop: '12px' }}>
              You are not on any waiting lists right now.
            </p>
          ) : (
            <div className="table-wrap" style={{ marginTop: '10px' }}>
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Position</th>
                    <th>Provider</th>
                    <th>Desired Date & Slot</th>
                    <th>Offer Timer</th>
                    <th>Status</th>
                    <th style={{ textAlign: 'right' }}>Action</th>
                  </tr>
                </thead>
                <tbody>
                  {waitlist.map((w) => (
                    <tr key={w.id}>
                      <td>
                        {w.queuePosition ? (
                          <span className="token-chip">#{w.queuePosition}</span>
                        ) : (
                          '—'
                        )}
                      </td>
                      <td>
                        <strong>{w.providerName}</strong>
                        <div className="text-muted" style={{ fontSize: '0.8rem' }}>
                          {w.specialization}
                        </div>
                      </td>
                      <td>
                        {w.desiredDate}
                        <div className="text-muted" style={{ fontSize: '0.78rem' }}>
                          {w.offeredStartTime
                            ? `Offered: ${w.offeredStartTime.slice(0, 5)} – ${w.offeredEndTime?.slice(0, 5)}`
                            : w.slotStartTime
                            ? `${w.slotStartTime.slice(0, 5)} – ${w.slotEndTime.slice(0, 5)}`
                            : 'Any slot on date'}
                        </div>
                      </td>
                      <td>
                        {w.status === 'NOTIFIED' && w.offerRemainingSeconds != null ? (
                          <span className="badge badge-warning">
                            <Clock size={12} /> {Math.ceil(w.offerRemainingSeconds / 60)}m left
                          </span>
                        ) : (
                          <span className="text-muted">—</span>
                        )}
                      </td>
                      <td>
                        <StatusBadge status={w.status} />
                      </td>
                      <td style={{ textAlign: 'right' }}>
                        <div className="action-group">
                          {w.status === 'NOTIFIED' && (
                            <>
                              <button
                                type="button"
                                className="btn btn-success btn-sm"
                                disabled={busyId === w.id}
                                onClick={() => handleAcceptOffer(w.id)}
                              >
                                <CheckCircle2 size={14} /> Accept & Book
                              </button>
                              <button
                                type="button"
                                className="btn btn-danger-outline btn-sm"
                                disabled={busyId === w.id}
                                onClick={() => handleRejectOffer(w.id)}
                              >
                                <XCircle size={14} /> Decline
                              </button>
                            </>
                          )}
                          {w.status === 'WAITING' && (
                            <button
                              type="button"
                              className="btn btn-danger-outline btn-sm"
                              disabled={busyId === w.id}
                              onClick={() => handleCancelWaitlist(w.id)}
                            >
                              <XCircle size={14} /> Leave
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      <div className="card">
        <div className="table-header-bar">
          <div>
            <h3>In-App Notifications ({unreadCount} unread)</h3>
            <p className="text-muted">Stay updated on bookings, queue turns, leaves, and opened slots</p>
          </div>
          {unreadCount > 0 && (
            <button type="button" className="btn btn-outline btn-sm" onClick={handleMarkAllRead}>
              <CheckCheck size={15} />
              Mark All Read
            </button>
          )}
        </div>

        {loading ? (
          <p className="text-muted" style={{ marginTop: '14px' }}>Loading notifications...</p>
        ) : notifications.length === 0 ? (
          <div style={{ marginTop: '16px' }}>
            <EmptyState
              icon={Bell}
              title="No notifications yet"
              description="Booking confirmations, waitlist offers, and reminders will appear here."
            />
          </div>
        ) : (
          <div className="notif-list">
            {notifications.map((n) => (
              <div
                key={n.id}
                className={`notif-item ${!n.isRead ? 'notif-item-unread' : ''}`}
              >
                <div className="notif-item-main">
                  <div className="notif-item-head">
                    <span className="badge badge-brand">{n.type?.replace('_', ' ')}</span>
                    <span className="text-muted" style={{ fontSize: '0.78rem' }}>
                      {n.createdAt ? new Date(n.createdAt).toLocaleString() : ''}
                    </span>
                  </div>
                  <h4 style={{ marginTop: '8px' }}>{n.title}</h4>
                  <p className="text-muted" style={{ marginTop: '4px' }}>
                    {n.message}
                  </p>
                </div>
                {!n.isRead && (
                  <button
                    type="button"
                    className="btn btn-outline btn-sm"
                    onClick={() => handleMarkRead(n.id)}
                  >
                    Mark Read
                  </button>
                )}
              </div>
            ))}
          </div>
        )}
      </div>

      <DigitalPassModal
        appointment={claimedPass}
        statusBanner={claimedPass ? 'Waitlist offer accepted! Your appointment is confirmed.' : ''}
        onClose={() => setClaimedPass(null)}
      />
    </DashboardLayout>
  );
}
