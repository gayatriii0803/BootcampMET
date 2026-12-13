import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  BriefcaseMedical,
  BookmarkCheck,
  CheckCircle2,
  Bell,
  Calendar,
  Star,
  ChevronLeft,
  ChevronRight,
  Radio,
  Users,
  Clock,
  MessageSquare,
  Mic,
} from 'lucide-react';
import DashboardLayout from '../../components/DashboardLayout';
import StatusBadge from '../../components/StatusBadge';
import DigitalPassModal, { DigitalPassCard } from '../../components/DigitalPassModal';
import SmartRecommendationsWidget from '../../components/SmartRecommendationsWidget';
import { customerNavItems } from '../../components/navConfig';
import { useAuth } from '../../context/AuthContext';
import { getMyAppointmentsApi } from '../../api/appointmentApi';
import { getProvidersApi } from '../../api/providerApi';
import { getMyFavoritesApi } from '../../api/favoriteApi';
import { getMyWaitlistApi } from '../../api/waitlistApi';
import { getUnreadNotificationCountApi } from '../../api/notificationApi';
import { getMyQueueTrackingApi } from '../../api/queueApi';
import { useQueueRealtime } from '../../hooks/useQueueRealtime';

const WEEKDAYS = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
const MONTHS = [
  'January',
  'February',
  'March',
  'April',
  'May',
  'June',
  'July',
  'August',
  'September',
  'October',
  'November',
  'December',
];

export default function CustomerDashboard() {
  const { user } = useAuth();
  const now = new Date();

  const [appointments, setAppointments] = useState([]);
  const [providers, setProviders] = useState([]);
  const [favoriteIds, setFavoriteIds] = useState([]);
  const [queueEntries, setQueueEntries] = useState([]);
  const [waitlistEntries, setWaitlistEntries] = useState([]);
  const [waitlistCount, setWaitlistCount] = useState(0);
  const [unreadCount, setUnreadCount] = useState(0);
  const [loading, setLoading] = useState(true);

  // User Appointment Calendar state
  const [calYear, setCalYear] = useState(now.getFullYear());
  const [calMonth, setCalMonth] = useState(now.getMonth() + 1);
  const [selectedAppt, setSelectedAppt] = useState(null);

  const loadStats = async () => {
    try {
      const [apptRes, provRes, waitRes, notifRes, queueRes, favRes] = await Promise.all([
        getMyAppointmentsApi(),
        getProvidersApi({ availableOnly: true }),
        getMyWaitlistApi(),
        getUnreadNotificationCountApi(),
        getMyQueueTrackingApi().catch(() => ({ data: [] })),
        getMyFavoritesApi().catch(() => ({ data: [] })),
      ]);
      setAppointments(apptRes.data || []);
      setProviders(provRes.data || []);
      setFavoriteIds(favRes.data || []);
      setQueueEntries(queueRes.data || []);
      const activeWait = (waitRes.data || []).filter((w) =>
        ['WAITING', 'NOTIFIED'].includes(w.status)
      );
      setWaitlistEntries(activeWait);
      setWaitlistCount(activeWait.length);
      setUnreadCount(notifRes.data?.unreadCount || 0);
    } catch {
      setAppointments([]);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadStats();
  }, []);

  useQueueRealtime(() => loadStats(), true);

  const activeBookings = appointments.filter((a) =>
    ['BOOKED', 'CHECKED_IN', 'WAITING', 'SERVING', 'IN_PROGRESS'].includes(a.status)
  );
  const completedBookings = appointments.filter((a) => a.status === 'COMPLETED');
  const nextBooking = activeBookings[0] || null;
  const primaryQueue = queueEntries[0] || null;

  // Build appointment calendar days for current month view
  const firstDayOffset = new Date(calYear, calMonth - 1, 1).getDay();
  const daysInMonth = new Date(calYear, calMonth, 0).getDate();
  const apptsByDate = appointments.reduce((acc, a) => {
    if (!acc[a.slotDate]) acc[a.slotDate] = [];
    acc[a.slotDate].push(a);
    return acc;
  }, {});

  const handlePrevMonth = () => {
    setCalMonth((m) => {
      if (m === 1) {
        setCalYear((y) => y - 1);
        return 12;
      }
      return m - 1;
    });
  };

  const handleNextMonth = () => {
    setCalMonth((m) => {
      if (m === 12) {
        setCalYear((y) => y + 1);
        return 1;
      }
      return m + 1;
    });
  };

  return (
    <DashboardLayout
      title={`Welcome, ${user?.fullName}`}
      subtitle="Live queue tracking, digital QR passes, and your interactive appointment calendar"
      navItems={customerNavItems}
    >
      <div className="edoc-stats-grid">
        <div className="card edoc-kpi-card">
          <div>
            <div className="edoc-kpi-num">{loading ? '...' : providers.length}</div>
            <div className="edoc-kpi-label">Available Providers</div>
          </div>
          <div className="edoc-kpi-icon">
            <BriefcaseMedical size={22} />
          </div>
        </div>

        <div className="card edoc-kpi-card">
          <div>
            <div className="edoc-kpi-num">{loading ? '...' : activeBookings.length}</div>
            <div className="edoc-kpi-label">Upcoming Bookings</div>
          </div>
          <div className="edoc-kpi-icon">
            <BookmarkCheck size={22} />
          </div>
        </div>

        <div className="card edoc-kpi-card">
          <div>
            <div className="edoc-kpi-num">{loading ? '...' : completedBookings.length}</div>
            <div className="edoc-kpi-label">Completed Visits</div>
          </div>
          <div className="edoc-kpi-icon">
            <CheckCircle2 size={22} />
          </div>
        </div>

        <div className="card edoc-kpi-card">
          <div>
            <div className="edoc-kpi-num">{loading ? '...' : unreadCount + waitlistCount}</div>
            <div className="edoc-kpi-label">Alerts & Waitlist</div>
          </div>
          <div className="edoc-kpi-icon">
            <Bell size={22} />
          </div>
        </div>
      </div>

      {/* Live Queue + QR Pass Highlight Row */}
      {(primaryQueue || nextBooking) && (
        <div className="edoc-split-grid" style={{ marginBottom: '22px' }}>
          {primaryQueue ? (
            <div className="card edoc-panel">
              <div className="table-header-bar">
                <div>
                  <h3 className="edoc-panel-title">My Live Queue</h3>
                  <p className="edoc-panel-sub">
                    {primaryQueue.providerName} ({primaryQueue.specialization})
                  </p>
                </div>
                <span className="badge badge-success">
                  <Radio size={12} /> Live
                </span>
              </div>

              <div className="queue-metrics-grid">
                <div className="mini-stat">
                  <span className="mini-label">Your Token</span>
                  <strong className="mini-value">
                    {primaryQueue.tokenCode || `A${String(primaryQueue.tokenNumber).padStart(3, '0')}`}
                  </strong>
                </div>
                <div className="mini-stat">
                  <span className="mini-label">Currently Serving</span>
                  <strong className="mini-value">
                    {primaryQueue.currentlyServingTokenCode || 'Waiting'}
                  </strong>
                </div>
                <div className="mini-stat">
                  <span className="mini-label">People Ahead</span>
                  <strong className="mini-value">
                    <Users size={15} style={{ verticalAlign: 'middle', marginRight: '4px' }} />
                    {primaryQueue.peopleAhead ?? 0}
                  </strong>
                </div>
                <div className="mini-stat">
                  <span className="mini-label">Expected Wait Range</span>
                  <strong className="mini-value text-success">
                    <Clock size={14} style={{ verticalAlign: 'middle', marginRight: '4px' }} />
                    {primaryQueue.status === 'SERVING' || primaryQueue.status === 'IN_PROGRESS'
                      ? 'Your Turn!'
                      : primaryQueue.estimatedWaitMinMinutes != null
                        ? `${primaryQueue.estimatedWaitMinMinutes}–${primaryQueue.estimatedWaitMaxMinutes} mins`
                        : `${primaryQueue.estimatedWaitMinutes} mins`}
                  </strong>
                </div>
              </div>

              {primaryQueue.predictionWindowText && (
                <p style={{ fontSize: '0.88rem', fontWeight: 600, color: 'var(--brand-primary-dark)', marginBottom: '6px' }}>
                  {primaryQueue.predictionWindowText}
                  {primaryQueue.predictionConfidence && (
                    <span className="badge badge-info" style={{ marginLeft: '8px' }}>
                      {primaryQueue.predictionConfidence}
                    </span>
                  )}
                </p>
              )}

              <p className="text-muted" style={{ fontSize: '0.8rem' }}>
                {primaryQueue.estimatedWaitNote}
                {primaryQueue.lastUpdatedAt &&
                  ` (Updated ${new Date(primaryQueue.lastUpdatedAt).toLocaleTimeString()})`}
              </p>

              <div className="edoc-panel-footer">
                <Link to="/customer/queue" className="btn btn-primary btn-full">
                  Open Full Live Queue Tracker
                </Link>
              </div>
            </div>
          ) : null}

          {nextBooking && (
            <div className="card edoc-panel">
              <DigitalPassCard appointment={nextBooking} compact />
            </div>
          )}
        </div>
      )}

      {waitlistEntries.length > 0 && (
        <div className="card" style={{ marginBottom: '22px' }}>
          <div className="table-header-bar">
            <div>
              <h3 className="edoc-panel-title">My Waitlist Positions & Timed Offers</h3>
              <p className="edoc-panel-sub">
                Track your priority rank or respond to opened slot offers immediately
              </p>
            </div>
            <Link to="/notifications" className="btn btn-primary btn-sm">
              Manage Waitlist & Offers
            </Link>
          </div>
          <div className="queue-metrics-grid" style={{ marginTop: '12px' }}>
            {waitlistEntries.map((w) => (
              <div key={w.id} className="mini-stat">
                <span className="mini-label">
                  {w.providerName} • {w.desiredDate}
                </span>
                <strong className="mini-value">
                  Position #{w.queuePosition || 1}{' '}
                  {w.status === 'NOTIFIED' ? '(Offer Active!)' : '(Waiting)'}
                </strong>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Quick Booking & Voice Concierge Banner */}
      <div
        className="card"
        style={{
          marginBottom: '22px',
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'center',
          gap: '12px',
          flexWrap: 'wrap',
        }}
      >
        <div>
          <h3 className="edoc-panel-title">
            <MessageSquare size={16} style={{ verticalAlign: 'middle', marginRight: '6px', color: 'var(--brand-primary)' }} />
            Quick Booking & Voice Desk
          </h3>
          <p className="edoc-panel-sub">
            Find open appointments, check queue wait times, or book hands-free by voice or chat
          </p>
        </div>
        <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
          <Link to="/customer/rewards" className="btn btn-soft-primary btn-sm">
            Rewards & Payments
          </Link>
          <Link to="/customer/assistant" className="btn btn-primary btn-sm">
            <Mic size={14} /> Open Quick Book
          </Link>
        </div>
      </div>

      {/* User Appointment Calendar */}
      <SmartRecommendationsWidget compact />

      <div className="card" style={{ marginBottom: '22px' }}>
        <div className="calendar-header">
          <div>
            <h3 className="edoc-panel-title">My Appointment Calendar</h3>
            <p className="edoc-panel-sub">
              Click any appointment pill to view its full details and downloadable QR Digital Pass
            </p>
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
            <button type="button" className="btn btn-outline btn-sm" onClick={handlePrevMonth}>
              <ChevronLeft size={15} />
            </button>
            <strong style={{ minWidth: '130px', textAlign: 'center', fontSize: '0.94rem' }}>
              {MONTHS[calMonth - 1]} {calYear}
            </strong>
            <button type="button" className="btn btn-outline btn-sm" onClick={handleNextMonth}>
              <ChevronRight size={15} />
            </button>
          </div>
        </div>

        <div className="calendar-legend">
          <span className="legend-pill">
            <span className="cal-dot" style={{ background: 'var(--brand-primary)' }} /> Upcoming
          </span>
          <span className="legend-pill">
            <span className="cal-dot cal-dot-available" /> Completed
          </span>
          <span className="legend-pill">
            <span className="cal-dot cal-dot-full" /> Cancelled
          </span>
        </div>

        <div className="calendar-grid-weekdays">
          {WEEKDAYS.map((wd) => (
            <div key={wd} className="calendar-weekday">
              {wd}
            </div>
          ))}
        </div>

        <div className="calendar-grid-days">
          {Array.from({ length: firstDayOffset }).map((_, i) => (
            <div key={`blank-${i}`} className="cal-day-empty" />
          ))}

          {Array.from({ length: daysInMonth }).map((_, idx) => {
            const dayNum = idx + 1;
            const dateStr = `${calYear}-${String(calMonth).padStart(2, '0')}-${String(dayNum).padStart(2, '0')}`;
            const dayAppts = apptsByDate[dateStr] || [];
            return (
              <div key={dateStr} className="user-cal-cell">
                <span className="user-cal-daynum">{dayNum}</span>
                <div className="user-cal-events">
                  {dayAppts.map((a) => {
                    const pillCls =
                      a.status === 'COMPLETED'
                        ? 'cal-event-done'
                        : a.status === 'CANCELLED' || a.status === 'NO_SHOW'
                        ? 'cal-event-cancelled'
                        : 'cal-event-upcoming';
                    return (
                      <button
                        key={a.id}
                        type="button"
                        className={`cal-event-pill ${pillCls}`}
                        onClick={() => setSelectedAppt(a)}
                        title={`${a.providerName} (${a.startTime?.slice(0, 5)}) - ${a.status}`}
                      >
                        {a.startTime?.slice(0, 5)} {a.providerName?.split(' ')[0]}
                      </button>
                    );
                  })}
                </div>
              </div>
            );
          })}
        </div>
      </div>

      <div className="edoc-split-grid">
        <div className="card edoc-panel">
          <div>
            <h3 className="edoc-panel-title">Your Upcoming Appointments</h3>
            <p className="edoc-panel-sub">
              Track your tokens, check in on arrival, or reschedule anytime.
            </p>
          </div>

          {activeBookings.length === 0 ? (
            <div className="empty-state" style={{ padding: '28px 12px' }}>
              <Calendar size={34} style={{ color: 'var(--brand-primary)', marginBottom: '8px' }} />
              <p className="text-muted">No upcoming appointments booked yet.</p>
            </div>
          ) : (
            <div className="table-wrap">
              <table className="data-table edoc-table">
                <thead>
                  <tr>
                    <th>Token</th>
                    <th>Provider</th>
                    <th>Date & Time</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {activeBookings.slice(0, 5).map((a) => (
                    <tr
                      key={a.id}
                      style={{ cursor: 'pointer' }}
                      onClick={() => setSelectedAppt(a)}
                    >
                      <td>
                        <span className="token-chip">
                          {a.tokenCode || `A${String(a.tokenNumber).padStart(3, '0')}`}
                        </span>
                      </td>
                      <td>
                        <strong>{a.providerName}</strong>
                        <div className="text-muted" style={{ fontSize: '0.76rem' }}>
                          {a.bookingReference}
                        </div>
                      </td>
                      <td>
                        {a.slotDate} ({a.startTime?.slice(0, 5)})
                      </td>
                      <td>
                        <StatusBadge status={a.status} />
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          <div className="edoc-panel-footer">
            <Link to="/customer/appointments" className="btn btn-primary btn-full">
              Show all Appointments
            </Link>
          </div>
        </div>

        <div className="card edoc-panel">
          <div>
            <h3 className="edoc-panel-title">Top Available Providers</h3>
            <p className="edoc-panel-sub">
              Browse specialists and book clash-free time slots via calendar.
            </p>
          </div>

          {providers.length === 0 ? (
            <div className="empty-state" style={{ padding: '28px 12px' }}>
              <BriefcaseMedical size={34} style={{ color: 'var(--brand-primary)', marginBottom: '8px' }} />
              <p className="text-muted">No providers currently accepting appointments.</p>
            </div>
          ) : (
            <div className="table-wrap">
              <table className="data-table edoc-table">
                <thead>
                  <tr>
                    <th>Provider</th>
                    <th>Specialization</th>
                    <th>Rating</th>
                    <th>Open Slots</th>
                  </tr>
                </thead>
                <tbody>
                  {providers.slice(0, 5).map((p) => (
                    <tr key={p.id}>
                      <td>
                        <Link
                          to={`/customer/providers/${p.id}/slots`}
                          style={{ color: 'var(--brand-primary)', fontWeight: 700 }}
                        >
                          {p.fullName}
                        </Link>
                      </td>
                      <td>{p.specialization}</td>
                      <td>
                        {p.reviewCount > 0 ? (
                          <span className="rating-pill">
                            <Star size={12} /> {p.averageRating} ({p.reviewCount})
                          </span>
                        ) : (
                          <span className="text-muted">New</span>
                        )}
                      </td>
                      <td>{p.availableSlotCount}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          <div className="edoc-panel-footer">
            <Link to="/customer/providers" className="btn btn-primary btn-full">
              Show all Providers & Slots
            </Link>
          </div>
        </div>
      </div>

      <DigitalPassModal
        appointment={selectedAppt}
        onClose={() => setSelectedAppt(null)}
      />

      {favoriteIds.length > 0 && providers.some((p) => favoriteIds.includes(p.id)) && (
        <div className="card" style={{ marginTop: '20px' }}>
          <div className="table-header-bar" style={{ marginBottom: '12px' }}>
            <div>
              <h3 className="edoc-panel-title">Your Saved Favorite Providers</h3>
              <p className="edoc-panel-sub">1-click quick booking with specialists you bookmarked</p>
            </div>
            <Link to="/customer/providers" className="btn btn-outline btn-sm">
              Manage Favorites
            </Link>
          </div>
          <div style={{ display: 'flex', gap: '12px', flexWrap: 'wrap' }}>
            {providers
              .filter((p) => favoriteIds.includes(p.id))
              .map((fav) => (
                <div
                  key={fav.id}
                  style={{
                    padding: '12px 14px',
                    borderRadius: '10px',
                    border: '1px solid var(--border-color)',
                    background: 'var(--bg-muted)',
                    minWidth: '220px',
                    display: 'flex',
                    flexDirection: 'column',
                    gap: '6px',
                  }}
                >
                  <strong>{fav.fullName}</strong>
                  <span className="text-muted" style={{ fontSize: '0.8rem' }}>
                    {fav.specialization} • {fav.availableSlotCount} slots open
                  </span>
                  <Link to={`/customer/providers/${fav.id}/slots`} className="btn btn-primary btn-sm">
                    Quick Book
                  </Link>
                </div>
              ))}
          </div>
        </div>
      )}
    </DashboardLayout>
  );
}
