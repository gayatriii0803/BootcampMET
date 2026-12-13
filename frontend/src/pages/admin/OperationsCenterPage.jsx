import { useEffect, useState } from 'react';
import {
  Activity,
  Users,
  Clock,
  RefreshCw,
  Radio,
  AlertCircle,
  TrendingUp,
  Scale,
  Building2,
  ArrowRight,
  Stethoscope,
  MessageSquareText,
  BellRing,
  UserPlus,
} from 'lucide-react';
import DashboardLayout from '../../components/DashboardLayout';
import DigitalPassModal from '../../components/DigitalPassModal';
import { adminNavItems } from '../../components/navConfig';
import { getBranchesApi } from '../../api/branchApi';
import { getProvidersApi } from '../../api/providerApi';
import { getSlotsByProviderApi } from '../../api/slotApi';
import { createWalkInBookingApi } from '../../api/queueApi';
import {
  getCrowdOverviewApi,
  getDigitalQueueTwinApi,
  getFeedbackIntelligenceApi,
  triggerReminderRunApi,
} from '../../api/intelligenceApi';
import { useQueueRealtime } from '../../hooks/useQueueRealtime';

const todayStr = () => new Date().toISOString().split('T')[0];

export default function OperationsCenterPage() {
  const [date, setDate] = useState(todayStr());
  const [branchId, setBranchId] = useState('');
  const [branches, setBranches] = useState([]);
  const [twin, setTwin] = useState(null);
  const [overview, setOverview] = useState(null);
  const [feedbackIntel, setFeedbackIntel] = useState(null);
  const [reminderNotice, setReminderNotice] = useState('');
  const [runningReminders, setRunningReminders] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Admin Walk-In Reception Desk state
  const [walkInOpen, setWalkInOpen] = useState(false);
  const [walkInProviders, setWalkInProviders] = useState([]);
  const [walkInProviderId, setWalkInProviderId] = useState('');
  const [walkInSlots, setWalkInSlots] = useState([]);
  const [walkInForm, setWalkInForm] = useState({
    timeSlotId: '',
    customerName: '',
    customerPhone: '',
    customerEmail: '',
    reason: '',
    visitMode: 'IN_PERSON',
  });
  const [submittingWalkIn, setSubmittingWalkIn] = useState(false);
  const [walkInPass, setWalkInPass] = useState(null);

  const loadAll = async (silent = false) => {
    if (!silent) setLoading(true);
    setError('');
    try {
      const [twinRes, overRes, branchRes, fbRes] = await Promise.all([
        getDigitalQueueTwinApi({ date, branchId: branchId || undefined }),
        getCrowdOverviewApi(date),
        getBranchesApi().catch(() => ({ data: [] })),
        getFeedbackIntelligenceApi().catch(() => ({ data: null })),
      ]);
      setTwin(twinRes.data);
      setOverview(overRes.data);
      setBranches(branchRes.data || []);
      setFeedbackIntel(fbRes.data);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load Intelligent Operations Center');
    } finally {
      if (!silent) setLoading(false);
    }
  };

  const handleRunReminders = async () => {
    setRunningReminders(true);
    setReminderNotice('');
    try {
      const res = await triggerReminderRunApi();
      setReminderNotice(
        `Reminder scan finished: ${res.data?.dispatchedCount ?? 0} upcoming reminder(s) dispatched.`
      );
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to trigger reminder run');
    } finally {
      setRunningReminders(false);
    }
  };

  const loadProviderSlotsForWalkIn = async (provId, targetDate = date) => {
    if (!provId) {
      setWalkInSlots([]);
      setWalkInForm((prev) => ({ ...prev, timeSlotId: '' }));
      return;
    }
    try {
      const slotRes = await getSlotsByProviderApi(provId, targetDate);
      const available = (slotRes.data || []).filter((s) => s.status === 'AVAILABLE');
      setWalkInSlots(available);
      setWalkInForm((prev) => ({
        ...prev,
        timeSlotId: available.length > 0 ? String(available[0].id) : '',
      }));
    } catch {
      setWalkInSlots([]);
      setWalkInForm((prev) => ({ ...prev, timeSlotId: '' }));
    }
  };

  const openAdminWalkIn = async () => {
    setError('');
    setReminderNotice('');
    setWalkInOpen(true);
    try {
      const res = await getProvidersApi({ availableOnly: true, branchId: branchId || '' });
      const list = res.data || [];
      setWalkInProviders(list);
      const firstId = list.length > 0 ? String(list[0].id) : '';
      setWalkInProviderId(firstId);
      setWalkInForm({
        timeSlotId: '',
        customerName: '',
        customerPhone: '',
        customerEmail: '',
        reason: '',
        visitMode: 'IN_PERSON',
      });
      await loadProviderSlotsForWalkIn(firstId, date);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load providers for walk-in desk');
      setWalkInOpen(false);
    }
  };

  const handleAdminWalkInSubmit = async (e) => {
    e.preventDefault();
    if (!walkInForm.timeSlotId) return;
    setSubmittingWalkIn(true);
    setError('');
    try {
      const res = await createWalkInBookingApi({
        ...walkInForm,
        timeSlotId: Number(walkInForm.timeSlotId),
      });
      setReminderNotice(
        `Reception Walk-In added: ${res.data.customerName} -> ${res.data.providerName} (Token ${res.data.tokenCode || `#${res.data.tokenNumber}`})`
      );
      setWalkInOpen(false);
      setWalkInPass(res.data);
      await loadAll(true);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to register walk-in visitor');
    } finally {
      setSubmittingWalkIn(false);
    }
  };

  useEffect(() => {
    loadAll();
  }, [date, branchId]);

  useQueueRealtime(() => loadAll(true), true);

  const congestionBadge = (level) => {
    if (level === 'HIGH') return 'badge-danger';
    if (level === 'MODERATE') return 'badge-warning';
    return 'badge-success';
  };

  return (
    <DashboardLayout
      title="Intelligent Operations Center"
      subtitle="Live Digital Queue Twin, statistical crowd prediction, demand forecasting, and workload balancing"
      navItems={adminNavItems}
    >
      <div className="card table-header-bar" style={{ marginBottom: '20px' }}>
        <div className="meta-row" style={{ flexWrap: 'wrap', gap: '10px' }}>
          <span className="badge badge-success">
            <Radio size={12} /> Real-Time Sync Active
          </span>
          {twin?.lastUpdatedAt && (
            <span className="text-muted" style={{ fontSize: '0.82rem' }}>
              Updated: <strong>{new Date(twin.lastUpdatedAt).toLocaleTimeString()}</strong>
            </span>
          )}
        </div>

        <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap', alignItems: 'center' }}>
          <input
            type="date"
            className="compact-input"
            value={date}
            onChange={(e) => setDate(e.target.value)}
          />
          <select
            className="compact-input"
            value={branchId}
            onChange={(e) => setBranchId(e.target.value)}
          >
            <option value="">All Branches</option>
            {branches.map((b) => (
              <option key={b.id} value={b.id}>
                {b.name} ({b.city})
              </option>
            ))}
          </select>
          <button type="button" className="btn btn-outline btn-sm" onClick={() => loadAll()}>
            <RefreshCw size={14} /> Refresh
          </button>
          <button type="button" className="btn btn-outline btn-sm" onClick={openAdminWalkIn}>
            <UserPlus size={14} /> + Walk-In Desk
          </button>
          <button
            type="button"
            className="btn btn-primary btn-sm"
            disabled={runningReminders}
            onClick={handleRunReminders}
          >
            <BellRing size={14} /> {runningReminders ? 'Checking...' : 'Run 24h/2h Reminders'}
          </button>
        </div>
      </div>

      {reminderNotice && (
        <div className="alert alert-success" style={{ marginBottom: '16px' }}>
          <BellRing size={16} />
          <span>{reminderNotice}</span>
        </div>
      )}

      {error && (
        <div className="alert alert-danger" style={{ marginBottom: '16px' }}>
          <AlertCircle size={16} />
          <span>{error}</span>
        </div>
      )}

      {loading && !twin ? (
        <div className="card">
          <p className="text-muted">Synchronizing Digital Queue Twin and predictive models...</p>
        </div>
      ) : (
        <>
          {/* Operations KPIs */}
          <div className="edoc-stats-grid" style={{ marginBottom: '22px' }}>
            <div className="card edoc-kpi-card">
              <div>
                <div className="edoc-kpi-num">{twin?.activeQueuesCount ?? 0}</div>
                <div className="edoc-kpi-label">Active Queue Lanes</div>
              </div>
              <div className="edoc-kpi-icon">
                <Activity size={20} />
              </div>
            </div>

            <div className="card edoc-kpi-card">
              <div>
                <div className="edoc-kpi-num">{twin?.totalWaitingUsers ?? 0}</div>
                <div className="edoc-kpi-label">Waiting Visitors</div>
              </div>
              <div className="edoc-kpi-icon">
                <Users size={20} />
              </div>
            </div>

            <div className="card edoc-kpi-card">
              <div>
                <div className="edoc-kpi-num">{twin?.currentlyServingCount ?? 0}</div>
                <div className="edoc-kpi-label">Serving Right Now</div>
              </div>
              <div className="edoc-kpi-icon">
                <Stethoscope size={20} />
              </div>
            </div>

            <div className="card edoc-kpi-card">
              <div>
                <div className="edoc-kpi-num">{twin?.averageWaitMinutes ?? 0}m</div>
                <div className="edoc-kpi-label">Avg Wait • Peak: {twin?.predictedPeakWindow || '11 AM'}</div>
              </div>
              <div className="edoc-kpi-icon">
                <Clock size={20} />
              </div>
            </div>
          </div>

          {/* 1. Digital Queue Twin */}
          <div className="card" style={{ marginBottom: '22px' }}>
            <div className="table-header-bar" style={{ marginBottom: '14px' }}>
              <div>
                <h3 className="edoc-panel-title">Live Digital Queue Twin</h3>
                <p className="edoc-panel-sub">
                  Real-time provider lanes • Available: {twin?.availableProvidersCount ?? 0} • Busy: {twin?.busyProvidersCount ?? 0}
                </p>
              </div>
              <span className={`badge ${congestionBadge(twin?.overallCongestion)}`}>
                Centre Congestion: {twin?.overallCongestion || 'LOW'}
              </span>
            </div>

            {!twin?.lanes?.length ? (
              <p className="text-muted">No provider lanes found for the selected branch.</p>
            ) : (
              <div className="card-grid-2">
                {twin.lanes.map((lane) => (
                  <div
                    key={lane.providerId}
                    style={{
                      border: '1px solid var(--border-color)',
                      borderRadius: '12px',
                      padding: '14px',
                      background: 'var(--bg-muted)',
                    }}
                  >
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: '8px' }}>
                      <div>
                        <strong style={{ fontSize: '0.98rem' }}>{lane.providerName}</strong>
                        <p className="text-muted" style={{ fontSize: '0.8rem' }}>
                          {lane.specialization} • {lane.branchName || 'Main Center'}
                        </p>
                      </div>
                      <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                        <span className={`badge ${lane.isAvailable ? 'badge-info' : 'badge-danger'}`}>
                          {lane.operationalState}
                        </span>
                        <span className={`badge ${congestionBadge(lane.congestionLevel)}`}>
                          {lane.congestionLevel}
                        </span>
                      </div>
                    </div>

                    <div
                      style={{
                        display: 'grid',
                        gridTemplateColumns: '1fr 1fr 1fr',
                        gap: '8px',
                        marginTop: '12px',
                        fontSize: '0.82rem',
                      }}
                    >
                      <div style={{ background: 'var(--bg-surface)', padding: '8px 10px', borderRadius: '8px', border: '1px solid var(--border-color)' }}>
                        <div className="text-muted">Serving</div>
                        <strong style={{ color: 'var(--brand-primary)', fontSize: '1rem' }}>
                          {lane.currentlyServingTokenCode || '—'}
                        </strong>
                      </div>
                      <div style={{ background: 'var(--bg-surface)', padding: '8px 10px', borderRadius: '8px', border: '1px solid var(--border-color)' }}>
                        <div className="text-muted">Next Up</div>
                        <strong style={{ color: 'var(--success)', fontSize: '1rem' }}>
                          {lane.nextTokenCode || '—'}
                        </strong>
                      </div>
                      <div style={{ background: 'var(--bg-surface)', padding: '8px 10px', borderRadius: '8px', border: '1px solid var(--border-color)' }}>
                        <div className="text-muted">Lane Wait</div>
                        <strong>{lane.estimatedLaneWaitMinutes}m ({lane.waitingCount})</strong>
                      </div>
                    </div>

                    <div style={{ marginTop: '10px', fontSize: '0.82rem' }}>
                      <span className="text-muted">Waiting Chain: </span>
                      {lane.waitingTokenCodes?.length > 0 ? (
                        <span style={{ display: 'inline-flex', alignItems: 'center', gap: '4px', flexWrap: 'wrap' }}>
                          {lane.waitingTokenCodes.map((tok, idx) => (
                            <span key={tok} style={{ display: 'inline-flex', alignItems: 'center', gap: '4px' }}>
                              <span className="token-chip">{tok}</span>
                              {idx < lane.waitingTokenCodes.length - 1 && <ArrowRight size={12} className="text-muted" />}
                            </span>
                          ))}
                        </span>
                      ) : (
                        <span className="text-muted">Empty queue</span>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>

          {/* 2. Crowd Prediction & Demand Forecasting */}
          <div className="edoc-split-grid" style={{ marginBottom: '22px' }}>
            <div className="card edoc-panel">
              <div className="table-header-bar" style={{ marginBottom: '12px' }}>
                <div>
                  <h3 className="edoc-panel-title">
                    <TrendingUp size={16} style={{ verticalAlign: 'middle', marginRight: '6px' }} />
                    Hourly Crowd & Peak Prediction
                  </h3>
                  <p className="edoc-panel-sub">
                    Combines target-day slot occupancy with 30-day historical bookings ({overview?.historicalSampleSize || 0} samples)
                  </p>
                </div>
              </div>

              <div style={{ display: 'flex', flexDirection: 'column', gap: '10px' }}>
                {(overview?.hourlyPeakForecast || []).map((w) => (
                  <div key={w.windowLabel} style={{ fontSize: '0.85rem' }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '4px' }}>
                      <strong>{w.windowLabel}</strong>
                      <span>
                        Booked: {w.actualBookedForDate} • Hist: {w.historicalBookings}{' '}
                        <span
                          className={`badge ${
                            w.expectedCrowd === 'High'
                              ? 'badge-danger'
                              : w.expectedCrowd === 'Moderate'
                                ? 'badge-warning'
                                : 'badge-success'
                          }`}
                          style={{ marginLeft: '6px' }}
                        >
                          {w.expectedCrowd}
                        </span>
                      </span>
                    </div>
                    <div style={{ height: '8px', background: '#e2e8f0', borderRadius: '999px', overflow: 'hidden' }}>
                      <div
                        style={{
                          width: `${Math.max(6, w.occupancyPct)}%`,
                          height: '100%',
                          background:
                            w.expectedCrowd === 'High'
                              ? '#dc2626'
                              : w.expectedCrowd === 'Moderate'
                                ? '#d97706'
                                : '#16a34a',
                        }}
                      />
                    </div>
                  </div>
                ))}
              </div>
            </div>

            <div className="card edoc-panel">
              <div className="table-header-bar" style={{ marginBottom: '12px' }}>
                <div>
                  <h3 className="edoc-panel-title">7-Day Demand Forecast vs Actual Bookings</h3>
                  <p className="edoc-panel-sub">{overview?.forecastDisclaimer}</p>
                </div>
              </div>

              <div className="table-wrap">
                <table className="data-table edoc-table">
                  <thead>
                    <tr>
                      <th>Day</th>
                      <th>Actual Booked</th>
                      <th>Predicted Total</th>
                      <th>Open Cap</th>
                      <th>Predicted Crowd</th>
                    </tr>
                  </thead>
                  <tbody>
                    {(overview?.dailyForecast || []).map((d) => (
                      <tr key={d.date}>
                        <td>
                          <strong>{d.dayName}</strong> <span className="text-muted">{d.date}</span>
                        </td>
                        <td>{d.actualBookedCount}</td>
                        <td>
                          <strong>{d.predictedBookings}</strong>
                        </td>
                        <td>{d.openCapacity}</td>
                        <td>
                          <span className={`badge ${congestionBadge(d.predictedLevel)}`}>
                            {d.predictedLevel}
                          </span>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          </div>

          {/* 3. Branch Demand + Smart Workload Balancing */}
          <div className="edoc-split-grid">
            <div className="card edoc-panel">
              <h3 className="edoc-panel-title" style={{ marginBottom: '12px' }}>
                <Building2 size={16} style={{ verticalAlign: 'middle', marginRight: '6px' }} />
                Branch-Wise Live Load & Forecast
              </h3>
              {!overview?.branchDemand?.length ? (
                <p className="text-muted">No active branches configured.</p>
              ) : (
                <div className="table-wrap">
                  <table className="data-table edoc-table">
                    <thead>
                      <tr>
                        <th>Branch</th>
                        <th>Today Actual</th>
                        <th>Active Queue</th>
                        <th>Utilization</th>
                        <th>Crowd</th>
                      </tr>
                    </thead>
                    <tbody>
                      {overview.branchDemand.map((b) => (
                        <tr key={b.branchId}>
                          <td>
                            <strong>{b.branchName}</strong>
                            <div className="text-muted" style={{ fontSize: '0.78rem' }}>{b.city}</div>
                          </td>
                          <td>{b.actualAppointmentsToday}</td>
                          <td>{b.activeQueueNow}</td>
                          <td>{b.utilizationPct}%</td>
                          <td>
                            <span className={`badge ${congestionBadge(b.predictedCrowdLevel)}`}>
                              {b.predictedCrowdLevel}
                            </span>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            <div className="card edoc-panel">
              <h3 className="edoc-panel-title" style={{ marginBottom: '6px' }}>
                <Scale size={16} style={{ verticalAlign: 'middle', marginRight: '6px' }} />
                Provider Workload Balancing Recommendations
              </h3>
              <p className="edoc-panel-sub" style={{ marginBottom: '12px' }}>
                Same-specialization alternatives suggested for new bookings (confirmed bookings are never moved automatically).
              </p>

              {!overview?.workloadRecommendations?.length ? (
                <div className="alert alert-success">
                  <span>All active specialists are balanced within healthy capacity limits.</span>
                </div>
              ) : (
                <div style={{ display: 'flex', flexDirection: 'column', gap: '10px' }}>
                  {overview.workloadRecommendations.map((rec) => (
                    <div
                      key={`${rec.overloadedProviderId}-${rec.suggestedProviderId}`}
                      style={{
                        padding: '12px',
                        borderRadius: '10px',
                        border: '1px solid var(--border-color)',
                        background: 'var(--bg-muted)',
                        fontSize: '0.84rem',
                      }}
                    >
                      <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '6px' }}>
                        <strong>
                          {rec.overloadedProviderName} ({rec.overloadedCapacityPct}% load) →{' '}
                          <span style={{ color: '#16a34a' }}>{rec.suggestedProviderName}</span>
                        </strong>
                        <span className="badge badge-info">{rec.specialization}</span>
                      </div>
                      <p className="text-muted" style={{ marginTop: '4px' }}>{rec.recommendationText}</p>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>

          {/* 4. AI Feedback Intelligence */}
          <div className="card" style={{ marginTop: '22px' }}>
            <div className="table-header-bar" style={{ marginBottom: '12px' }}>
              <div>
                <h3 className="edoc-panel-title">
                  <MessageSquareText size={16} style={{ verticalAlign: 'middle', marginRight: '6px' }} />
                  Customer Feedback Intelligence
                </h3>
                <p className="edoc-panel-sub">
                  Aggregated sentiment & complaint topics from moderated customer reviews (no private PII exposed)
                </p>
              </div>
              {feedbackIntel && (
                <span
                  className={`badge ${
                    feedbackIntel.overallSentiment === 'POSITIVE'
                      ? 'badge-success'
                      : feedbackIntel.overallSentiment === 'NEGATIVE'
                        ? 'badge-danger'
                        : 'badge-info'
                  }`}
                >
                  Sentiment: {feedbackIntel.overallSentiment} ({feedbackIntel.averageRating}/5 ★)
                </span>
              )}
            </div>

            {!feedbackIntel || feedbackIntel.totalReviews === 0 ? (
              <p className="text-muted">No customer feedback submissions to analyze yet.</p>
            ) : (
              <>
                <p style={{ marginBottom: '12px', fontSize: '0.9rem' }}>
                  {feedbackIntel.executiveSummary}
                </p>

                <div className="queue-metrics-grid" style={{ marginBottom: '16px' }}>
                  <div className="mini-stat">
                    <span className="mini-label">Total Reviews</span>
                    <strong className="mini-value">{feedbackIntel.totalReviews}</strong>
                  </div>
                  <div className="mini-stat">
                    <span className="mini-label">Positive</span>
                    <strong className="mini-value text-success">{feedbackIntel.positivePercentage}%</strong>
                  </div>
                  <div className="mini-stat">
                    <span className="mini-label">Negative</span>
                    <strong className="mini-value" style={{ color: '#dc2626' }}>{feedbackIntel.negativePercentage}%</strong>
                  </div>
                  <div className="mini-stat">
                    <span className="mini-label">Neutral</span>
                    <strong className="mini-value">{feedbackIntel.neutralPercentage}%</strong>
                  </div>
                </div>

                <div className="edoc-split-grid">
                  <div>
                    <strong style={{ fontSize: '0.88rem' }}>Most Appreciated Aspects</strong>
                    {feedbackIntel.mostAppreciatedServices?.length ? (
                      <div style={{ display: 'flex', flexWrap: 'wrap', gap: '6px', marginTop: '8px' }}>
                        {feedbackIntel.mostAppreciatedServices.map((t) => (
                          <span key={t.category} className="badge badge-success">
                            {t.category} ({t.count})
                          </span>
                        ))}
                      </div>
                    ) : (
                      <p className="text-muted" style={{ fontSize: '0.82rem', marginTop: '6px' }}>None detected yet.</p>
                    )}
                  </div>

                  <div>
                    <strong style={{ fontSize: '0.88rem' }}>Common Complaints</strong>
                    {feedbackIntel.commonComplaints?.length ? (
                      <div style={{ display: 'flex', flexWrap: 'wrap', gap: '6px', marginTop: '8px' }}>
                        {feedbackIntel.commonComplaints.map((t) => (
                          <span key={t.category} className="badge badge-danger">
                            {t.category} ({t.count})
                          </span>
                        ))}
                      </div>
                    ) : (
                      <p className="text-muted" style={{ fontSize: '0.82rem', marginTop: '6px' }}>No recurring complaints flagged.</p>
                    )}
                  </div>
                </div>

                {feedbackIntel.providerSummaries?.length > 0 && (
                  <div className="table-wrap" style={{ marginTop: '16px' }}>
                    <table className="data-table edoc-table">
                      <thead>
                        <tr>
                          <th>Provider</th>
                          <th>Reviews</th>
                          <th>Avg Rating</th>
                          <th>Positive %</th>
                          <th>Top Strength</th>
                          <th>Complaint Focus</th>
                        </tr>
                      </thead>
                      <tbody>
                        {feedbackIntel.providerSummaries.map((ps) => (
                          <tr key={ps.providerId}>
                            <td>
                              <strong>{ps.providerName}</strong>
                              <div className="text-muted" style={{ fontSize: '0.76rem' }}>{ps.specialization}</div>
                            </td>
                            <td>{ps.totalReviews}</td>
                            <td>{ps.averageRating} ★</td>
                            <td>{ps.positivePercentage}%</td>
                            <td>{ps.topCompliment || '—'}</td>
                            <td>{ps.topComplaint || 'None'}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}

                {feedbackIntel.monthlyTrends?.length > 0 && (
                  <div style={{ marginTop: '14px', display: 'flex', flexWrap: 'wrap', gap: '8px' }}>
                    {feedbackIntel.monthlyTrends.map((mt) => (
                      <span key={mt.month} className="badge badge-info">
                        {mt.month}: {mt.positivePercentage}% positive ({mt.totalReviews} reviews)
                      </span>
                    ))}
                  </div>
                )}
              </>
            )}
          </div>
        </>
      )}

      {/* Admin Reception Walk-In Modal */}
      {walkInOpen && (
        <div className="modal-backdrop">
          <div className="modal-card">
            <h3 className="edoc-panel-title">Reception Walk-In Desk ({date})</h3>
            <p className="text-muted" style={{ marginTop: '4px', marginBottom: '14px' }}>
              Place an in-person or virtual walk-in visitor directly into any provider&apos;s live checked-in queue.
            </p>
            <form onSubmit={handleAdminWalkInSubmit} className="form-stack">
              <div className="form-group">
                <label>Select Provider</label>
                <select
                  value={walkInProviderId}
                  onChange={(e) => {
                    setWalkInProviderId(e.target.value);
                    loadProviderSlotsForWalkIn(e.target.value, date);
                  }}
                  required
                >
                  {walkInProviders.length === 0 ? (
                    <option value="">No available providers</option>
                  ) : (
                    walkInProviders.map((p) => (
                      <option key={p.id} value={p.id}>
                        {p.fullName} — {p.specialization}
                      </option>
                    ))
                  )}
                </select>
              </div>

              <div className="form-group">
                <label>Select Open Slot</label>
                <select
                  value={walkInForm.timeSlotId}
                  onChange={(e) => setWalkInForm({ ...walkInForm, timeSlotId: e.target.value })}
                  required
                >
                  {walkInSlots.length === 0 ? (
                    <option value="">No open slots on {date}</option>
                  ) : (
                    walkInSlots.map((s) => (
                      <option key={s.id} value={s.id}>
                        {s.startTime.slice(0, 5)} – {s.endTime.slice(0, 5)} ({s.remainingCapacity} open)
                      </option>
                    ))
                  )}
                </select>
              </div>

              <div className="form-group">
                <label>Visitor Full Name</label>
                <input
                  type="text"
                  value={walkInForm.customerName}
                  onChange={(e) => setWalkInForm({ ...walkInForm, customerName: e.target.value })}
                  placeholder="e.g. Rohan Verma"
                  required
                />
              </div>

              <div className="form-row-2">
                <div className="form-group">
                  <label>Mobile Number (Optional SMS)</label>
                  <input
                    type="text"
                    value={walkInForm.customerPhone}
                    onChange={(e) => setWalkInForm({ ...walkInForm, customerPhone: e.target.value })}
                    placeholder="9876543210"
                  />
                </div>
                <div className="form-group">
                  <label>Visit Mode</label>
                  <select
                    value={walkInForm.visitMode}
                    onChange={(e) => setWalkInForm({ ...walkInForm, visitMode: e.target.value })}
                  >
                    <option value="IN_PERSON">In-Person Visit</option>
                    <option value="VIRTUAL">Video Consultation</option>
                  </select>
                </div>
              </div>

              <div className="form-group">
                <label>Notes (Optional)</label>
                <input
                  type="text"
                  value={walkInForm.reason}
                  onChange={(e) => setWalkInForm({ ...walkInForm, reason: e.target.value })}
                  placeholder="Walk-in consultation"
                />
              </div>

              <div style={{ display: 'flex', gap: '10px', justifyContent: 'flex-end' }}>
                <button type="button" className="btn btn-outline" onClick={() => setWalkInOpen(false)}>
                  Cancel
                </button>
                <button
                  type="submit"
                  className="btn btn-primary"
                  disabled={submittingWalkIn || !walkInForm.timeSlotId}
                >
                  {submittingWalkIn ? 'Registering...' : 'Add & Generate QR Pass'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      <DigitalPassModal
        appointment={walkInPass}
        statusBanner={
          walkInPass
            ? `Walk-In Visitor Checked In! Token ${walkInPass.tokenCode || `#${walkInPass.tokenNumber}`} assigned.`
            : ''
        }
        onClose={() => setWalkInPass(null)}
      />
    </DashboardLayout>
  );
}
