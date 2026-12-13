import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  BriefcaseMedical,
  Users,
  BookmarkCheck,
  Activity,
  Download,
  AlertCircle,
  Calendar,
  Megaphone,
  Trophy,
  Star,
  CheckCircle2,
  Radio,
  Clock,
  Mail,
} from 'lucide-react';
import DashboardLayout from '../../components/DashboardLayout';
import StatusBadge from '../../components/StatusBadge';
import { adminNavItems } from '../../components/navConfig';
import {
  broadcastNotificationApi,
  getAdminAppointmentsApi,
  getAdminLeaderboardApi,
  getAdminProvidersApi,
  getAdminQueueDashboardApi,
  getAdminQueuesApi,
  getAdminStatsApi,
  getAdminWeeklyAnalyticsApi,
  getEmailStatusApi,
  sendTestEmailApi,
} from '../../api/adminApi';
import { useQueueRealtime } from '../../hooks/useQueueRealtime';

const todayStr = () => new Date().toISOString().split('T')[0];

export default function AdminDashboard() {
  const [stats, setStats] = useState(null);
  const [queueDashboard, setQueueDashboard] = useState(null);
  const [appointments, setAppointments] = useState([]);
  const [providers, setProviders] = useState([]);
  const [queues, setQueues] = useState([]);
  const [weeklyAnalytics, setWeeklyAnalytics] = useState([]);
  const [leaderboard, setLeaderboard] = useState([]);
  const [emailStatus, setEmailStatus] = useState(null);
  const [testEmailTo, setTestEmailTo] = useState('');
  const [sendingTestEmail, setSendingTestEmail] = useState(false);
  const [emailNotice, setEmailNotice] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Broadcast announcement modal state
  const [broadcastOpen, setBroadcastOpen] = useState(false);
  const [broadcastForm, setBroadcastForm] = useState({
    title: '',
    message: '',
    targetRole: 'ALL',
  });
  const [broadcasting, setBroadcasting] = useState(false);
  const [broadcastSuccess, setBroadcastSuccess] = useState('');
  const [broadcastError, setBroadcastError] = useState('');

  const loadData = async (silent = false) => {
    if (!silent) setLoading(true);
    setError('');
    try {
      const [statsRes, apptRes, provRes, queueRes, weeklyRes, leaderRes, qDashRes, mailRes] = await Promise.all([
        getAdminStatsApi(),
        getAdminAppointmentsApi(),
        getAdminProvidersApi(),
        getAdminQueuesApi(todayStr()),
        getAdminWeeklyAnalyticsApi(),
        getAdminLeaderboardApi().catch(() => ({ data: [] })),
        getAdminQueueDashboardApi(todayStr()).catch(() => ({ data: null })),
        getEmailStatusApi().catch(() => ({ data: null })),
      ]);
      setStats(statsRes.data);
      setAppointments(apptRes.data || []);
      setProviders(provRes.data || []);
      setQueues(queueRes.data || []);
      setWeeklyAnalytics(weeklyRes.data || []);
      setLeaderboard(leaderRes.data || []);
      setQueueDashboard(qDashRes.data);
      setEmailStatus(mailRes.data);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load admin analytics');
    } finally {
      if (!silent) setLoading(false);
    }
  };

  const handleBroadcastSubmit = async (e) => {
    e.preventDefault();
    setBroadcasting(true);
    setBroadcastError('');
    setBroadcastSuccess('');
    try {
      const res = await broadcastNotificationApi({
        title: broadcastForm.title.trim(),
        message: broadcastForm.message.trim(),
        targetRole: broadcastForm.targetRole === 'ALL' ? null : broadcastForm.targetRole,
      });
      setBroadcastSuccess(res.message || 'Broadcast announcement sent successfully');
      setBroadcastForm({ title: '', message: '', targetRole: 'ALL' });
      setBroadcastOpen(false);
    } catch (err) {
      setBroadcastError(err.response?.data?.message || 'Failed to send broadcast announcement');
    } finally {
      setBroadcasting(false);
    }
  };

  const handleSendTestEmail = async (e) => {
    e.preventDefault();
    if (!testEmailTo.trim()) return;
    setSendingTestEmail(true);
    setEmailNotice('');
    setError('');
    try {
      const res = await sendTestEmailApi(testEmailTo.trim());
      if (res.data) {
        setEmailNotice(res.message || `Test confirmation email sent to ${testEmailTo.trim()}`);
        setTestEmailTo('');
      } else {
        setError(res.message || 'Could not deliver test email. Verify server email variables.');
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Test email request failed');
    } finally {
      setSendingTestEmail(false);
    }
  };

  useEffect(() => {
    loadData();
  }, []);

  useQueueRealtime(() => loadData(true), true);

  const handleExportCsv = () => {
    const headers = [
      'BookingRef',
      'Token',
      'Customer',
      'Provider',
      'Specialization',
      'Date',
      'StartTime',
      'Status',
    ];
    const rows = appointments.map((a) => [
      a.bookingReference,
      a.tokenNumber,
      `"${(a.customerName || '').replace(/"/g, '""')}"`,
      `"${(a.providerName || '').replace(/"/g, '""')}"`,
      `"${(a.specialization || '').replace(/"/g, '""')}"`,
      a.slotDate,
      a.startTime,
      a.status,
    ]);
    const csv = [headers.join(','), ...rows.map((r) => r.join(','))].join('\n');
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `queueflow-appointments-${todayStr()}.csv`;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(url);
  };

  const upcomingAppointments = appointments
    .filter((a) => ['BOOKED', 'CHECKED_IN', 'WAITING', 'SERVING', 'IN_PROGRESS'].includes(a.status))
    .slice(0, 5);
  const maxDailyTotal = Math.max(1, ...weeklyAnalytics.map((d) => d.totalBookings || 0));

  return (
    <DashboardLayout
      title="Status"
      subtitle="Platform analytics, upcoming appointments, and live queue monitoring"
      navItems={adminNavItems}
    >
      {broadcastSuccess && (
        <div className="alert alert-success">
          <CheckCircle2 size={16} />
          <span>{broadcastSuccess}</span>
        </div>
      )}
      {error && (
        <div className="alert alert-danger">
          <AlertCircle size={16} />
          <span>{error}</span>
        </div>
      )}

      <div
        className="card"
        style={{
          marginBottom: '20px',
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'center',
          gap: '12px',
          flexWrap: 'wrap',
        }}
      >
        <div>
          <strong>Admin Operations & Announcements</strong>
          <p className="text-muted" style={{ fontSize: '0.84rem' }}>
            Send platform-wide alerts to customers and providers or export booking reports
          </p>
        </div>
        <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap' }}>
          <Link to="/admin/operations" className="btn btn-primary btn-sm">
            <Activity size={14} /> Intelligent Operations Center
          </Link>
          <Link to="/admin/insights" className="btn btn-soft-primary btn-sm">
            <Activity size={14} /> Analytics, Waitlist & Audit Logs
          </Link>
          <button
            type="button"
            className="btn btn-primary btn-sm"
            onClick={() => {
              setBroadcastError('');
              setBroadcastOpen(true);
            }}
          >
            <Megaphone size={14} /> Broadcast Announcement
          </button>
          <button type="button" className="btn btn-outline btn-sm" onClick={handleExportCsv}>
            <Download size={14} /> Export CSV
          </button>
        </div>
      </div>

      <div className="edoc-stats-grid">
        <div className="card edoc-kpi-card">
          <div>
            <div className="edoc-kpi-num">{loading ? '...' : stats?.totalProviders ?? 0}</div>
            <div className="edoc-kpi-label">Providers</div>
          </div>
          <div className="edoc-kpi-icon">
            <BriefcaseMedical size={22} />
          </div>
        </div>

        <div className="card edoc-kpi-card">
          <div>
            <div className="edoc-kpi-num">{loading ? '...' : stats?.totalCustomers ?? 0}</div>
            <div className="edoc-kpi-label">Customers</div>
          </div>
          <div className="edoc-kpi-icon">
            <Users size={22} />
          </div>
        </div>

        <div className="card edoc-kpi-card">
          <div>
            <div className="edoc-kpi-num">{loading ? '...' : stats?.activeQueueCount ?? 0}</div>
            <div className="edoc-kpi-label">Active Bookings</div>
          </div>
          <div className="edoc-kpi-icon">
            <BookmarkCheck size={22} />
          </div>
        </div>

        <div className="card edoc-kpi-card">
          <div>
            <div className="edoc-kpi-num">{loading ? '...' : queues.length}</div>
            <div className="edoc-kpi-label">Today&apos;s Queue</div>
          </div>
          <div className="edoc-kpi-icon">
            <Activity size={22} />
          </div>
        </div>
      </div>

      {/* Live Queue Monitoring Summary & Provider-Wise Queue Stats */}
      {queueDashboard && (
        <div className="card" style={{ marginBottom: '22px' }}>
          <div className="table-header-bar">
            <div>
              <h3 className="edoc-panel-title">Real-Time Live Queue Overview (Today)</h3>
              <p className="edoc-panel-sub">
                Synchronized across customer, provider, and kiosk queues
                {queueDashboard.lastUpdatedAt &&
                  ` • Updated ${new Date(queueDashboard.lastUpdatedAt).toLocaleTimeString()}`}
              </p>
            </div>
            <span className="badge badge-success">
              <Radio size={12} /> Live SSE Sync
            </span>
          </div>

          <div className="queue-metrics-grid" style={{ marginTop: '14px', marginBottom: '18px' }}>
            <div className="mini-stat">
              <span className="mini-label">Active Queues</span>
              <strong className="mini-value">{queueDashboard.totalActiveQueues}</strong>
            </div>
            <div className="mini-stat">
              <span className="mini-label">Currently Serving</span>
              <strong className="mini-value text-success">{queueDashboard.currentlyServingCount}</strong>
            </div>
            <div className="mini-stat">
              <span className="mini-label">Total Checked-In</span>
              <strong className="mini-value">{queueDashboard.totalCheckedIn}</strong>
            </div>
            <div className="mini-stat">
              <span className="mini-label">Completed Today</span>
              <strong className="mini-value">{queueDashboard.completedToday}</strong>
            </div>
            <div className="mini-stat">
              <span className="mini-label">Avg Waiting Time</span>
              <strong className="mini-value">
                <Clock size={14} style={{ verticalAlign: 'middle', marginRight: '4px' }} />
                {queueDashboard.averageWaitingMinutes} mins
              </strong>
            </div>
          </div>

          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Provider</th>
                  <th>Specialization</th>
                  <th>Status</th>
                  <th>Serving Token</th>
                  <th>Active Queue</th>
                  <th>Checked-In</th>
                  <th>Completed</th>
                  <th>Effective Avg</th>
                  <th>Est. Tail Wait</th>
                </tr>
              </thead>
              <tbody>
                {(queueDashboard.providerStats || []).map((ps) => (
                  <tr key={ps.providerId}>
                    <td>
                      <strong>{ps.providerName}</strong>
                    </td>
                    <td>{ps.specialization}</td>
                    <td>
                      <span className={`badge ${ps.available ? 'badge-success' : 'badge-danger'}`}>
                        {ps.available ? 'Available' : 'Paused'}
                      </span>
                    </td>
                    <td>
                      {ps.currentlyServingTokenCode ? (
                        <span className="token-chip">{ps.currentlyServingTokenCode}</span>
                      ) : (
                        <span className="text-muted">Idle</span>
                      )}
                    </td>
                    <td>{ps.activeQueueCount}</td>
                    <td>{ps.checkedInCount}</td>
                    <td>{ps.completedToday}</td>
                    <td>{ps.effectiveServiceMinutes}m</td>
                    <td>{ps.estimatedQueueWaitMinutes} mins</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      <div className="edoc-split-grid">
        <div className="card edoc-panel">
          <div className="table-header-bar">
            <div>
              <h3 className="edoc-panel-title">Upcoming Appointments</h3>
              <p className="edoc-panel-sub">
                Quick access to active bookings across the platform.
              </p>
            </div>
            <button type="button" className="btn btn-outline btn-sm" onClick={handleExportCsv}>
              <Download size={14} /> Export CSV
            </button>
          </div>

          {upcomingAppointments.length === 0 ? (
            <div className="empty-state" style={{ padding: '28px 12px' }}>
              <Calendar size={34} style={{ color: 'var(--brand-primary)', marginBottom: '8px' }} />
              <p className="text-muted">No upcoming appointments scheduled right now.</p>
            </div>
          ) : (
            <div className="table-wrap">
              <table className="data-table edoc-table">
                <thead>
                  <tr>
                    <th>Token / Ref</th>
                    <th>Customer</th>
                    <th>Provider</th>
                    <th>Date & Time</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {upcomingAppointments.map((a) => (
                    <tr key={a.id}>
                      <td>
                        <strong>#{a.tokenNumber}</strong>
                        <div className="text-muted" style={{ fontSize: '0.76rem' }}>
                          {a.bookingReference}
                        </div>
                      </td>
                      <td>{a.customerName}</td>
                      <td>{a.providerName}</td>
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
            <Link to="/admin/users" className="btn btn-primary btn-full">
              Show all Appointments
            </Link>
          </div>
        </div>

        <div className="card edoc-panel">
          <div>
            <h3 className="edoc-panel-title">Registered Providers & Open Slots</h3>
            <p className="edoc-panel-sub">
              Quick overview of providers, average wait durations, and ratings.
            </p>
          </div>

          {providers.length === 0 ? (
            <div className="empty-state" style={{ padding: '28px 12px' }}>
              <BriefcaseMedical size={34} style={{ color: 'var(--brand-primary)', marginBottom: '8px' }} />
              <p className="text-muted">No providers registered yet.</p>
            </div>
          ) : (
            <div className="table-wrap">
              <table className="data-table edoc-table">
                <thead>
                  <tr>
                    <th>Provider</th>
                    <th>Specialization</th>
                    <th>Open Slots</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {providers.slice(0, 5).map((p) => (
                    <tr key={p.id}>
                      <td>
                        <strong>{p.fullName}</strong>
                      </td>
                      <td>{p.specialization}</td>
                      <td>{p.availableSlotCount}</td>
                      <td>
                        <span className={`badge ${p.isAvailable ? 'badge-success' : 'badge-danger'}`}>
                          {p.isAvailable ? 'Available' : 'Paused'}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          <div className="edoc-panel-footer">
            <Link to="/admin/users" className="btn btn-primary btn-full">
              Show all Providers & Users
            </Link>
          </div>
        </div>
      </div>

      <div className="card" style={{ marginTop: '24px' }}>
        <div className="table-header-bar">
          <div>
            <h3 className="edoc-panel-title">7-Day Booking & Completion Trend</h3>
            <p className="edoc-panel-sub">
              Daily total bookings vs. completed visits over the last 7 days
            </p>
          </div>
          <div style={{ display: 'flex', gap: '14px', fontSize: '0.82rem' }}>
            <span className="legend-item">
              <span className="legend-dot" style={{ background: 'var(--brand-primary)' }} /> Total
            </span>
            <span className="legend-item">
              <span className="legend-dot" style={{ background: 'var(--success)' }} /> Completed
            </span>
          </div>
        </div>

        <div className="analytics-chart-grid">
          {weeklyAnalytics.map((day) => {
            const totalPct = Math.round(((day.totalBookings || 0) / maxDailyTotal) * 100);
            const compPct = Math.round(((day.completedCount || 0) / maxDailyTotal) * 100);
            return (
              <div key={day.date} className="chart-col">
                <div className="chart-bars">
                  <div
                    className="chart-bar-total"
                    style={{ height: `${Math.max(6, totalPct)}%` }}
                    title={`Total: ${day.totalBookings}`}
                  />
                  <div
                    className="chart-bar-done"
                    style={{ height: `${Math.max(6, compPct)}%` }}
                    title={`Completed: ${day.completedCount}`}
                  />
                </div>
                <strong style={{ fontSize: '0.84rem' }}>{day.totalBookings}</strong>
                <span className="text-muted" style={{ fontSize: '0.74rem' }}>
                  {String(day.date).slice(5)}
                </span>
              </div>
            );
          })}
        </div>
      </div>

      <div className="card" style={{ marginTop: '24px' }}>
        <div className="table-header-bar">
          <div>
            <h3 className="edoc-panel-title">Top Providers Leaderboard</h3>
            <p className="edoc-panel-sub">
              Ranked by completed appointments and verified customer ratings
            </p>
          </div>
          <span className="badge badge-brand">
            <Trophy size={13} /> Top Performers
          </span>
        </div>

        {leaderboard.length === 0 ? (
          <p className="text-muted">No provider leaderboard data available yet.</p>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Rank</th>
                  <th>Provider</th>
                  <th>Specialization</th>
                  <th>Completed</th>
                  <th>Total Bookings</th>
                  <th>Avg Rating</th>
                </tr>
              </thead>
              <tbody>
                {leaderboard.slice(0, 8).map((row, idx) => (
                  <tr key={row.providerId}>
                    <td>
                      <strong style={{ color: 'var(--brand-primary)' }}>#{idx + 1}</strong>
                    </td>
                    <td>
                      <strong>{row.providerName}</strong>
                    </td>
                    <td>{row.specialization}</td>
                    <td>{row.completedAppointments}</td>
                    <td>{row.totalAppointments}</td>
                    <td>
                      <span className="rating-pill">
                        <Star size={12} fill="currentColor" />{' '}
                        {Number(row.averageRating || 0).toFixed(1)} ({row.reviewCount})
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Production Ticket Email Gateway Card */}
      <div className="card" style={{ marginTop: '22px' }}>
        <div className="table-header-bar" style={{ marginBottom: '12px' }}>
          <div>
            <h3 className="edoc-panel-title">
              <Mail size={16} style={{ verticalAlign: 'middle', marginRight: '6px' }} />
              Production Ticket Email Gateway
            </h3>
            <p className="edoc-panel-sub">
              Automatically emails HTML booking confirmations + PDF QR tickets when users book, reschedule, or pay
            </p>
          </div>
          <span className={`badge ${emailStatus?.configured ? 'badge-success' : 'badge-warning'}`}>
            {emailStatus?.configured
              ? `Active: ${emailStatus.activeDriver}`
              : 'Not Configured (Set RESEND_API_KEY or SMTP)'}
          </span>
        </div>

        <p className="text-muted" style={{ fontSize: '0.84rem', marginBottom: '12px' }}>
          Sender: <strong>{emailStatus?.senderAddress || 'Not configured'}</strong> • PDF QR Ticket Attachment:{' '}
          <strong>{emailStatus?.pdfTicketAttachmentEnabled ? 'Enabled' : 'Disabled'}</strong>
        </p>

        {emailNotice && (
          <div className="alert alert-success" style={{ marginBottom: '12px' }}>
            <CheckCircle2 size={16} />
            <span>{emailNotice}</span>
          </div>
        )}

        <form onSubmit={handleSendTestEmail} style={{ display: 'flex', gap: '10px', flexWrap: 'wrap' }}>
          <input
            type="email"
            className="compact-input"
            style={{ minWidth: '260px', flex: 1 }}
            value={testEmailTo}
            onChange={(e) => setTestEmailTo(e.target.value)}
            placeholder="Enter any recipient email to send a live test..."
            required
          />
          <button type="submit" className="btn btn-primary btn-sm" disabled={sendingTestEmail}>
            <Mail size={14} /> {sendingTestEmail ? 'Sending...' : 'Send Test Ticket Email'}
          </button>
        </form>
      </div>

      {broadcastOpen && (
        <div className="modal-backdrop">
          <div className="modal-card">
            <h3 className="edoc-panel-title">Broadcast Platform Announcement</h3>
            <p className="text-muted" style={{ marginTop: '4px', marginBottom: '16px' }}>
              Deliver an instant in-app alert to active customers, providers, or everyone.
            </p>

            {broadcastError && (
              <div className="alert alert-danger" style={{ marginBottom: '12px' }}>
                <AlertCircle size={16} />
                <span>{broadcastError}</span>
              </div>
            )}

            <form onSubmit={handleBroadcastSubmit} className="form-stack">
              <div className="form-group">
                <label>Target Audience</label>
                <select
                  value={broadcastForm.targetRole}
                  onChange={(e) =>
                    setBroadcastForm({ ...broadcastForm, targetRole: e.target.value })
                  }
                >
                  <option value="ALL">All Active Users (Customers & Providers)</option>
                  <option value="CUSTOMER">Customers Only</option>
                  <option value="PROVIDER">Providers Only</option>
                </select>
              </div>

              <div className="form-group">
                <label>Announcement Title</label>
                <input
                  type="text"
                  maxLength={150}
                  value={broadcastForm.title}
                  onChange={(e) => setBroadcastForm({ ...broadcastForm, title: e.target.value })}
                  placeholder="e.g. Extended Evening Consultation Hours"
                  required
                />
              </div>

              <div className="form-group">
                <label>Message</label>
                <textarea
                  rows="4"
                  maxLength={1000}
                  value={broadcastForm.message}
                  onChange={(e) => setBroadcastForm({ ...broadcastForm, message: e.target.value })}
                  placeholder="Write a clear announcement for users..."
                  required
                />
              </div>

              <div style={{ display: 'flex', gap: '10px', justifyContent: 'flex-end' }}>
                <button
                  type="button"
                  className="btn btn-outline"
                  onClick={() => setBroadcastOpen(false)}
                >
                  Cancel
                </button>
                <button type="submit" className="btn btn-primary" disabled={broadcasting}>
                  <Megaphone size={15} /> {broadcasting ? 'Sending...' : 'Send Broadcast'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </DashboardLayout>
  );
}
