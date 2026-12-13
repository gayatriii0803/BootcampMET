import { useEffect, useState } from 'react';
import {
  UserCheck,
  Play,
  CheckCircle2,
  UserX,
  RefreshCw,
  AlertCircle,
  ListOrdered,
  UserPlus,
  QrCode,
  Megaphone,
  SkipForward,
  Radio,
  PauseCircle,
  PlayCircle,
  Video,
  ExternalLink,
  ArrowRightLeft,
  Users,
} from 'lucide-react';
import DashboardLayout from '../../components/DashboardLayout';
import StatusBadge from '../../components/StatusBadge';
import EmptyState from '../../components/EmptyState';
import QrScannerModal from '../../components/QrScannerModal';
import DigitalPassModal from '../../components/DigitalPassModal';
import { providerNavItems } from '../../components/navConfig';
import {
  callNextCustomerApi,
  checkInAppointmentApi,
  checkInByRefApi,
  completeAppointmentApi,
  createWalkInBookingApi,
  getProviderQueueApi,
  skipAppointmentApi,
  toggleProviderQueuePauseApi,
  transferQueueAppointmentApi,
  updateAppointmentPriorityApi,
  updateAppointmentStatusApi,
} from '../../api/queueApi';
import { getProvidersApi } from '../../api/providerApi';
import { getMySlotsApi } from '../../api/slotApi';
import { useQueueRealtime } from '../../hooks/useQueueRealtime';

const todayStr = () => new Date().toISOString().split('T')[0];

export default function QueueManagementPage() {
  const [date, setDate] = useState(todayStr());
  const [overview, setOverview] = useState(null);
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState(null);
  const [refInput, setRefInput] = useState('');
  const [success, setSuccess] = useState('');
  const [error, setError] = useState('');

  // QR Scanner modal state
  const [qrOpen, setQrOpen] = useState(false);

  // Walk-in modal state
  const [walkInOpen, setWalkInOpen] = useState(false);
  const [openSlots, setOpenSlots] = useState([]);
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

  // Queue Transfer modal state
  const [transferTarget, setTransferTarget] = useState(null);
  const [peerProviders, setPeerProviders] = useState([]);
  const [transferProviderId, setTransferProviderId] = useState('');
  const [transferReason, setTransferReason] = useState('');
  const [submittingTransfer, setSubmittingTransfer] = useState(false);

  // Post-visit completion summary modal state
  const [completeTarget, setCompleteTarget] = useState(null);
  const [completionNotes, setCompletionNotes] = useState('');
  const [followUpSuggestedDays, setFollowUpSuggestedDays] = useState('');

  const loadQueue = async (targetDate = date, silent = false) => {
    if (!silent) setLoading(true);
    setError('');
    try {
      const res = await getProviderQueueApi(targetDate);
      setOverview(res.data);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load provider queue');
    } finally {
      if (!silent) setLoading(false);
    }
  };

  useEffect(() => {
    loadQueue(date);
  }, [date]);

  useQueueRealtime(() => loadQueue(date, true), true);

  const runAction = async (appointmentId, actionFn, successMsg) => {
    setBusyId(appointmentId);
    setSuccess('');
    setError('');
    try {
      await actionFn(appointmentId);
      setSuccess(successMsg);
      await loadQueue(date, true);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to update appointment status');
    } finally {
      setBusyId(null);
    }
  };

  const handlePriorityChange = async (entry, nextPriority) => {
    if (!nextPriority || nextPriority === (entry.queuePriority || 'NORMAL')) return;
    let note = '';
    if (nextPriority === 'EMERGENCY' || nextPriority === 'PRIORITY') {
      note = window.prompt(
        `Reason for elevating ${entry.customerName} to ${nextPriority}:`,
        nextPriority === 'EMERGENCY' ? 'Urgent triage priority' : 'Priority assistance'
      ) ?? '';
    }
    setBusyId(entry.appointmentId);
    setSuccess('');
    setError('');
    try {
      await updateAppointmentPriorityApi(entry.appointmentId, nextPriority, note);
      setSuccess(`Priority updated to ${nextPriority} for ${entry.customerName}`);
      await loadQueue(date, true);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to update queue priority');
    } finally {
      setBusyId(null);
    }
  };

  const priorityBadgeClass = (p) => {
    if (p === 'EMERGENCY') return 'badge-danger';
    if (p === 'PRIORITY') return 'badge-warning';
    return 'badge-brand';
  };

  const handleQuickRefCheckIn = async (e) => {
    e.preventDefault();
    if (!refInput.trim()) return;
    setSuccess('');
    setError('');
    try {
      const res = await checkInByRefApi(refInput.trim());
      setSuccess(
        `Checked in ${res.data.customerName} (${res.data.tokenCode || `#${res.data.tokenNumber}`}, ${res.data.bookingReference})`
      );
      setRefInput('');
      await loadQueue(date, true);
    } catch (err) {
      setError(err.response?.data?.message || 'Could not find/check in booking reference');
    }
  };

  const handleCallNext = async () => {
    setBusyId('call-next');
    setSuccess('');
    setError('');
    try {
      const res = await callNextCustomerApi(date);
      const next = res.data;
      setSuccess(
        `Now serving Token ${next.tokenCode || `#${next.tokenNumber}`} — ${next.customerName} (${next.bookingReference})`
      );
      await loadQueue(date, true);
    } catch (err) {
      setError(err.response?.data?.message || 'No checked-in or booked customer waiting in queue');
    } finally {
      setBusyId(null);
    }
  };

  const openWalkInModal = async () => {
    setError('');
    setSuccess('');
    setWalkInOpen(true);
    try {
      const res = await getMySlotsApi(date);
      const available = (res.data || []).filter((s) => s.status === 'AVAILABLE');
      setOpenSlots(available);
      setWalkInForm({
        timeSlotId: available.length > 0 ? String(available[0].id) : '',
        customerName: '',
        customerPhone: '',
        customerEmail: '',
        reason: '',
        visitMode: 'IN_PERSON',
      });
    } catch (err) {
      setError(err.response?.data?.message || 'Could not load open slots for walk-in');
      setWalkInOpen(false);
    }
  };

  const handleWalkInSubmit = async (e) => {
    e.preventDefault();
    if (!walkInForm.timeSlotId) return;
    setSubmittingWalkIn(true);
    setError('');
    try {
      const res = await createWalkInBookingApi({
        ...walkInForm,
        timeSlotId: Number(walkInForm.timeSlotId),
      });
      setSuccess(
        `Walk-in visitor ${res.data.customerName} added! Token ${res.data.tokenCode || `#${res.data.tokenNumber}`} (${res.data.bookingReference}).`
      );
      setWalkInOpen(false);
      setWalkInPass(res.data);
      await loadQueue(date, true);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to add walk-in visitor');
    } finally {
      setSubmittingWalkIn(false);
    }
  };

  const openTransferModal = async (entry) => {
    setTransferTarget(entry);
    setTransferReason('');
    setTransferProviderId('');
    setError('');
    try {
      const res = await getProvidersApi({ availableOnly: true });
      const others = (res.data || []).filter((p) => p.id !== overview?.providerId);
      setPeerProviders(others);
      if (others.length > 0) {
        setTransferProviderId(String(others[0].id));
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load peer providers');
      setTransferTarget(null);
    }
  };

  const handleConfirmTransfer = async (e) => {
    e.preventDefault();
    if (!transferTarget || !transferProviderId) return;
    setSubmittingTransfer(true);
    setError('');
    setSuccess('');
    try {
      const res = await transferQueueAppointmentApi(transferTarget.appointmentId, {
        targetProviderId: Number(transferProviderId),
        reason: transferReason.trim() || null,
      });
      setSuccess(
        `Transferred ${transferTarget.customerName} to ${res.data.providerName} (New Token ${res.data.tokenCode})`
      );
      setTransferTarget(null);
      await loadQueue(date, true);
    } catch (err) {
      setError(err.response?.data?.message || 'Queue transfer failed');
    } finally {
      setSubmittingTransfer(false);
    }
  };

  const handleTogglePause = async () => {
    const currentlyPaused = Boolean(overview?.queuePaused);
    let msg = '';
    if (!currentlyPaused) {
      msg =
        window.prompt(
          'Broadcast message to waiting customers while queue is paused:',
          'Provider on urgent break — resuming in 10 minutes'
        ) ?? '';
      if (msg === null) return;
    }
    setBusyId('pause-toggle');
    setError('');
    setSuccess('');
    try {
      await toggleProviderQueuePauseApi(!currentlyPaused, msg);
      setSuccess(!currentlyPaused ? 'Queue paused and waiting customers notified.' : 'Queue resumed!');
      await loadQueue(date, true);
    } catch (err) {
      setError(err.response?.data?.message || 'Could not update queue pause status');
    } finally {
      setBusyId(null);
    }
  };

  const openCompleteModal = (entry) => {
    setCompleteTarget(entry);
    setCompletionNotes('');
    setFollowUpSuggestedDays('');
  };

  const handleConfirmComplete = async (e) => {
    e.preventDefault();
    if (!completeTarget) return;
    setBusyId(completeTarget.appointmentId);
    setError('');
    setSuccess('');
    try {
      await completeAppointmentApi(completeTarget.appointmentId, {
        completionNotes: completionNotes.trim() || null,
        followUpSuggestedDays: followUpSuggestedDays ? Number(followUpSuggestedDays) : null,
      });
      setSuccess(
        `Token ${completeTarget.tokenCode || `#${completeTarget.tokenNumber}`} marked COMPLETED`
      );
      setCompleteTarget(null);
      await loadQueue(date, true);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to complete visit');
    } finally {
      setBusyId(null);
    }
  };

  const servingEntry =
    overview?.activeQueue?.find((e) => e.status === 'SERVING' || e.status === 'IN_PROGRESS') || null;
  const waitingEntries =
    overview?.activeQueue?.filter((e) => e.status !== 'SERVING' && e.status !== 'IN_PROGRESS') || [];

  return (
    <DashboardLayout
      title="Live Queue & QR Check-In Console"
      subtitle="Scan digital passes, manage waiting tokens, call next, skip, or mark no-show in real time"
      navItems={providerNavItems}
    >
      <div className="card filter-bar">
        <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
          <label style={{ fontWeight: 600, fontSize: '0.88rem' }}>Queue Date:</label>
          <input
            type="date"
            className="compact-input"
            value={date}
            onChange={(e) => setDate(e.target.value)}
          />
          <span className="badge badge-success">
            <Radio size={12} /> Live Sync
          </span>
        </div>

        <form
          onSubmit={handleQuickRefCheckIn}
          style={{ display: 'flex', gap: '8px', flex: 1, minWidth: '240px' }}
        >
          <div className="search-input-wrap">
            <QrCode size={16} className="search-icon" />
            <input
              type="text"
              placeholder="Manual Check-In by Ref (e.g. T9-20261212-AB12)"
              value={refInput}
              onChange={(e) => setRefInput(e.target.value)}
            />
          </div>
          <button type="submit" className="btn btn-soft-primary btn-sm">
            Check In
          </button>
        </form>

        <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
          <button
            type="button"
            className="btn btn-primary btn-sm"
            onClick={() => setQrOpen(true)}
          >
            <QrCode size={14} /> Scan QR Pass
          </button>
          <button
            type="button"
            className="btn btn-success btn-sm"
            onClick={handleCallNext}
            disabled={busyId === 'call-next'}
          >
            <Megaphone size={14} /> {busyId === 'call-next' ? 'Calling...' : 'Call Next'}
          </button>
          <button type="button" className="btn btn-outline btn-sm" onClick={openWalkInModal}>
            <UserPlus size={14} /> + Walk-In
          </button>
          <button
            type="button"
            className={`btn btn-sm ${overview?.queuePaused ? 'btn-primary' : 'btn-danger-outline'}`}
            disabled={busyId === 'pause-toggle'}
            onClick={handleTogglePause}
          >
            {overview?.queuePaused ? <PlayCircle size={14} /> : <PauseCircle size={14} />}
            {overview?.queuePaused ? 'Resume Queue' : 'Pause Queue'}
          </button>
          <button type="button" className="btn btn-outline btn-sm" onClick={() => loadQueue(date)}>
            <RefreshCw size={14} />
          </button>
        </div>
      </div>

      {overview && (
        <div className="edoc-stats-grid" style={{ marginTop: '16px' }}>
          <div className="card edoc-kpi-card">
            <div>
              <div className="edoc-kpi-num">
                {overview.currentlyServingTokenCode ||
                  (overview.currentlyServingToken ? `A${String(overview.currentlyServingToken).padStart(3, '0')}` : 'Idle')}
              </div>
              <div className="edoc-kpi-label">Currently Serving</div>
            </div>
          </div>
          <div className="card edoc-kpi-card">
            <div>
              <div className="edoc-kpi-num">{overview.waitingCount ?? waitingEntries.length}</div>
              <div className="edoc-kpi-label">Checked-In / Waiting</div>
            </div>
          </div>
          <div className="card edoc-kpi-card">
            <div>
              <div className="edoc-kpi-num">{overview.completedCount}</div>
              <div className="edoc-kpi-label">Completed ({overview.date})</div>
            </div>
          </div>
          <div className="card edoc-kpi-card">
            <div>
              <div className="edoc-kpi-num">
                {overview.effectiveServiceMinutes ?? overview.avgServiceMinutes}m
              </div>
              <div className="edoc-kpi-label">
                Smart Avg. Service Time
              </div>
            </div>
          </div>
        </div>
      )}

      {success && (
        <div className="alert alert-success" style={{ marginTop: '16px' }}>
          <CheckCircle2 size={16} />
          <span>{success}</span>
        </div>
      )}
      {error && (
        <div className="alert alert-danger" style={{ marginTop: '16px' }}>
          <AlertCircle size={16} />
          <span>{error}</span>
        </div>
      )}

      {overview?.queuePaused && (
        <div className="alert alert-danger" style={{ marginTop: '16px', justifyContent: 'space-between', flexWrap: 'wrap', gap: '8px' }}>
          <span>
            <strong>QUEUE PAUSED:</strong> {overview.queuePauseMessage || 'Waiting visitors see this alert live.'}
          </span>
          <button type="button" className="btn btn-outline btn-sm" onClick={handleTogglePause}>
            Resume Now
          </button>
        </div>
      )}

      {/* Currently Serving Spotlight */}
      {servingEntry && (
        <div className="card serving-spotlight" style={{ marginTop: '18px' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '16px', flexWrap: 'wrap' }}>
            <div>
              <span className="badge badge-success">CURRENTLY SERVING</span>
              <div style={{ display: 'flex', alignItems: 'center', gap: '12px', marginTop: '8px', flexWrap: 'wrap' }}>
                <span className="token-chip" style={{ fontSize: '1.05rem', padding: '6px 12px' }}>
                  {servingEntry.tokenCode || `#${servingEntry.tokenNumber}`}
                </span>
                <h3 style={{ margin: 0 }}>
                  {servingEntry.patientName || servingEntry.customerName}
                </h3>
                {servingEntry.patientName && (
                  <span className="badge badge-brand">
                    <Users size={12} /> {servingEntry.patientRelationship || 'Dependent'} (Acct: {servingEntry.customerName})
                  </span>
                )}
                {servingEntry.visitMode === 'VIRTUAL' && (
                  <span className="badge badge-info">
                    <Video size={12} /> Video Call
                  </span>
                )}
                <span className="ref-chip">{servingEntry.bookingReference}</span>
              </div>
              <p className="text-muted" style={{ marginTop: '4px', fontSize: '0.84rem' }}>
                Slot: {servingEntry.startTime?.slice(0, 5)} – {servingEntry.endTime?.slice(0, 5)}
                {servingEntry.serviceName ? ` • ${servingEntry.serviceName}` : ''}
                {servingEntry.reason ? ` • ${servingEntry.reason}` : ''}
              </p>
              {servingEntry.intakeNotes && (
                <p className="text-muted" style={{ marginTop: '4px', fontSize: '0.82rem' }}>
                  <strong>Intake:</strong> {servingEntry.intakeNotes}
                  {servingEntry.hasAttachment && servingEntry.attachmentDataUrl && (
                    <>
                      {' '}
                      •{' '}
                      <a
                        href={servingEntry.attachmentDataUrl}
                        download={servingEntry.attachmentName || 'report'}
                        style={{ color: 'var(--brand-primary)', textDecoration: 'underline' }}
                      >
                        Download {servingEntry.attachmentName || 'Report'}
                      </a>
                    </>
                  )}
                </p>
              )}
            </div>
            <div className="action-group">
              {servingEntry.visitMode === 'VIRTUAL' && servingEntry.meetingUrl && (
                <a
                  href={servingEntry.meetingUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="btn btn-primary btn-sm"
                >
                  <Video size={15} /> Join Video Call <ExternalLink size={12} />
                </a>
              )}
              <button
                type="button"
                className="btn btn-success btn-sm"
                disabled={busyId === servingEntry.appointmentId}
                onClick={() => openCompleteModal(servingEntry)}
              >
                <CheckCircle2 size={15} /> Complete Visit
              </button>
              <button
                type="button"
                className="btn btn-danger-outline btn-sm"
                disabled={busyId === servingEntry.appointmentId}
                onClick={() =>
                  runAction(
                    servingEntry.appointmentId,
                    (id) => updateAppointmentStatusApi(id, 'NO_SHOW'),
                    `Token ${servingEntry.tokenCode || `#${servingEntry.tokenNumber}`} marked NO_SHOW`
                  )
                }
              >
                <UserX size={15} /> No Show
              </button>
            </div>
          </div>
        </div>
      )}

      <div className="card" style={{ marginTop: '20px' }}>
        <div className="table-header-bar">
          <div>
            <h3 className="edoc-panel-title">Active Waiting & Booked Queue</h3>
            <p className="edoc-panel-sub">
              Effective service prediction: {overview?.effectiveServiceMinutes ?? overview?.avgServiceMinutes ?? 15} mins/visit
              {overview?.lastUpdatedAt && ` • Updated ${new Date(overview.lastUpdatedAt).toLocaleTimeString()}`}
            </p>
          </div>
          <span className="badge badge-brand">{overview?.totalInQueue || 0} Total Active</span>
        </div>

        {loading ? (
          <p className="text-muted" style={{ marginTop: '14px' }}>Loading queue...</p>
        ) : !overview || overview.activeQueue.length === 0 ? (
          <div style={{ marginTop: '16px' }}>
            <EmptyState
              icon={ListOrdered}
              title="Queue is empty for this date"
              description="No active booked or checked-in appointments remain for this date."
            />
          </div>
        ) : (
          <div className="table-wrap">
            <table className="data-table edoc-table">
              <thead>
                <tr>
                  <th>Pos</th>
                  <th>Token</th>
                  <th>Customer</th>
                  <th>Priority</th>
                  <th>Slot</th>
                  <th>Est. Wait</th>
                  <th>Status</th>
                  <th style={{ textAlign: 'right' }}>Queue Actions</th>
                </tr>
              </thead>
              <tbody>
                {overview.activeQueue.map((entry) => {
                  const isServing = entry.status === 'SERVING' || entry.status === 'IN_PROGRESS';
                  const isWaitingOrChecked = entry.status === 'CHECKED_IN' || entry.status === 'WAITING';
                  const tokenLabel =
                    entry.tokenCode ||
                    (entry.tokenNumber != null ? `A${String(entry.tokenNumber).padStart(3, '0')}` : '-');

                  return (
                    <tr key={entry.appointmentId}>
                      <td>
                        <strong>#{entry.queuePosition}</strong>
                      </td>
                      <td>
                        <span className="token-chip">{tokenLabel}</span>
                      </td>
                      <td>
                        <strong>{entry.patientName || entry.customerName}</strong>
                        <div className="text-muted" style={{ fontSize: '0.8rem' }}>
                          {entry.bookingReference}
                          {entry.patientName && (
                            <>
                              {' '}
                              •{' '}
                              <span className="badge badge-brand" style={{ fontSize: '0.7rem', padding: '1px 6px' }}>
                                {entry.patientRelationship || 'Dependent'} (by {entry.customerName})
                              </span>
                            </>
                          )}
                          {entry.visitMode === 'VIRTUAL' && (
                            <>
                              {' '}
                              •{' '}
                              <span className="badge badge-info" style={{ fontSize: '0.7rem', padding: '1px 6px' }}>
                                <Video size={10} /> Video
                              </span>
                            </>
                          )}
                          {entry.serviceName ? ` • ${entry.serviceName}` : ''}
                          {entry.skippedCount > 0 ? ` • Skipped ×${entry.skippedCount}` : ''}
                          {entry.priorityNote ? ` • ${entry.priorityNote}` : ''}
                        </div>
                        {entry.intakeNotes && (
                          <div className="text-muted" style={{ fontSize: '0.76rem', marginTop: '2px' }}>
                            Intake: {entry.intakeNotes.slice(0, 80)}
                            {entry.hasAttachment && entry.attachmentDataUrl && (
                              <>
                                {' '}
                                •{' '}
                                <a
                                  href={entry.attachmentDataUrl}
                                  download={entry.attachmentName || 'report'}
                                  style={{ color: 'var(--brand-primary)', textDecoration: 'underline' }}
                                >
                                  Report
                                </a>
                              </>
                            )}
                          </div>
                        )}
                      </td>
                      <td>
                        <div style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                          <span className={`badge ${priorityBadgeClass(entry.queuePriority)}`}>
                            {entry.queuePriority || 'NORMAL'}
                          </span>
                          <select
                            className="compact-input"
                            style={{ fontSize: '0.76rem', padding: '2px 6px' }}
                            value={entry.queuePriority || 'NORMAL'}
                            disabled={busyId === entry.appointmentId}
                            onChange={(e) => handlePriorityChange(entry, e.target.value)}
                            aria-label={`Priority for ${entry.customerName}`}
                          >
                            <option value="NORMAL">Normal</option>
                            <option value="PRIORITY">Priority</option>
                            <option value="EMERGENCY">Emergency</option>
                          </select>
                        </div>
                      </td>
                      <td>
                        {entry.startTime?.slice(0, 5)} – {entry.endTime?.slice(0, 5)}
                      </td>
                      <td>{isServing ? 'Serving Now' : `${entry.estimatedWaitMinutes} mins`}</td>
                      <td>
                        <StatusBadge status={entry.status} />
                      </td>
                      <td style={{ textAlign: 'right' }}>
                        <div className="action-group">
                          {entry.status === 'BOOKED' && (
                            <button
                              type="button"
                              className="btn btn-outline btn-sm"
                              disabled={busyId === entry.appointmentId}
                              onClick={() =>
                                runAction(
                                  entry.appointmentId,
                                  checkInAppointmentApi,
                                  `Token ${tokenLabel} checked in`
                                )
                              }
                            >
                              <UserCheck size={14} /> Check In
                            </button>
                          )}
                          {(entry.status === 'BOOKED' || isWaitingOrChecked) && (
                            <button
                              type="button"
                              className="btn btn-primary btn-sm"
                              disabled={busyId === entry.appointmentId}
                              onClick={() =>
                                runAction(
                                  entry.appointmentId,
                                  (id) => updateAppointmentStatusApi(id, 'SERVING'),
                                  `Started serving Token ${tokenLabel}`
                                )
                              }
                            >
                              <Play size={14} /> Serve
                            </button>
                          )}
                          {(entry.status === 'BOOKED' || isWaitingOrChecked) && (
                            <button
                              type="button"
                              className="btn btn-outline btn-sm"
                              disabled={busyId === entry.appointmentId}
                              onClick={() =>
                                runAction(
                                  entry.appointmentId,
                                  skipAppointmentApi,
                                  `Token ${tokenLabel} moved back in queue`
                                )
                              }
                            >
                              <SkipForward size={14} /> Skip
                            </button>
                          )}
                          {(entry.status === 'BOOKED' || isWaitingOrChecked) && (
                            <button
                              type="button"
                              className="btn btn-outline btn-sm"
                              disabled={busyId === entry.appointmentId}
                              onClick={() => openTransferModal(entry)}
                            >
                              <ArrowRightLeft size={14} /> Transfer
                            </button>
                          )}
                          {(isWaitingOrChecked || isServing) && (
                            <button
                              type="button"
                              className="btn btn-outline btn-sm"
                              disabled={busyId === entry.appointmentId}
                              onClick={() => openCompleteModal(entry)}
                            >
                              <CheckCircle2 size={14} /> Complete
                            </button>
                          )}
                          {(entry.status === 'BOOKED' || isWaitingOrChecked || isServing) && (
                            <button
                              type="button"
                              className="btn btn-danger-outline btn-sm"
                              disabled={busyId === entry.appointmentId}
                              onClick={() =>
                                runAction(
                                  entry.appointmentId,
                                  (id) => updateAppointmentStatusApi(id, 'NO_SHOW'),
                                  `Token ${tokenLabel} marked NO_SHOW`
                                )
                              }
                            >
                              <UserX size={14} /> No Show
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {overview && overview.finishedEntries.length > 0 && (
        <div className="card" style={{ marginTop: '20px' }}>
          <h3 className="edoc-panel-title">
            Completed / Closed Today ({overview.finishedEntries.length})
          </h3>
          <div className="table-wrap">
            <table className="data-table edoc-table">
              <thead>
                <tr>
                  <th>Token</th>
                  <th>Booking Ref</th>
                  <th>Customer</th>
                  <th>Slot</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {overview.finishedEntries.map((entry) => (
                  <tr key={entry.appointmentId}>
                    <td>{entry.tokenCode || `#${entry.tokenNumber}`}</td>
                    <td>{entry.bookingReference}</td>
                    <td>{entry.customerName}</td>
                    <td>
                      {entry.startTime?.slice(0, 5)} – {entry.endTime?.slice(0, 5)}
                    </td>
                    <td>
                      <StatusBadge status={entry.status} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* QR Scanner & Digital Pass Modal */}
      <QrScannerModal
        open={qrOpen}
        onClose={() => setQrOpen(false)}
        onCheckInSuccess={() => loadQueue(date, true)}
      />

      {/* Walk-In Visitor Modal */}
      {walkInOpen && (
        <div className="modal-backdrop">
          <div className="modal-card">
            <h3 className="edoc-panel-title">Add Walk-In Visitor ({date})</h3>
            <p className="text-muted" style={{ marginTop: '4px', marginBottom: '16px' }}>
              Assign an open slot and place the walk-in visitor straight into the checked-in queue.
            </p>

            {openSlots.length === 0 ? (
              <div>
                <p className="text-muted">
                  No open slots available on {date}. Create a slot in Sessions & Slots first.
                </p>
                <div style={{ marginTop: '16px', textAlign: 'right' }}>
                  <button
                    type="button"
                    className="btn btn-outline"
                    onClick={() => setWalkInOpen(false)}
                  >
                    Close
                  </button>
                </div>
              </div>
            ) : (
              <form onSubmit={handleWalkInSubmit} className="form-stack">
                <div className="form-group">
                  <label>Select Open Slot</label>
                  <select
                    value={walkInForm.timeSlotId}
                    onChange={(e) =>
                      setWalkInForm({ ...walkInForm, timeSlotId: e.target.value })
                    }
                    required
                  >
                    {openSlots.map((s) => (
                      <option key={s.id} value={s.id}>
                        {s.startTime.slice(0, 5)} – {s.endTime.slice(0, 5)} ({s.remainingCapacity}{' '}
                        seats left)
                      </option>
                    ))}
                  </select>
                </div>

                <div className="form-group">
                  <label>Visitor Full Name</label>
                  <input
                    type="text"
                    value={walkInForm.customerName}
                    onChange={(e) =>
                      setWalkInForm({ ...walkInForm, customerName: e.target.value })
                    }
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
                      onChange={(e) =>
                        setWalkInForm({ ...walkInForm, customerPhone: e.target.value })
                      }
                      placeholder="9876543210"
                    />
                  </div>
                  <div className="form-group">
                    <label>Email (Optional Confirmation)</label>
                    <input
                      type="email"
                      value={walkInForm.customerEmail}
                      onChange={(e) =>
                        setWalkInForm({ ...walkInForm, customerEmail: e.target.value })
                      }
                      placeholder="visitor@gmail.com"
                    />
                  </div>
                </div>

                <div className="form-group">
                  <label>Visit Mode</label>
                  <select
                    value={walkInForm.visitMode}
                    onChange={(e) => setWalkInForm({ ...walkInForm, visitMode: e.target.value })}
                  >
                    <option value="IN_PERSON">In-Person Counter Visit</option>
                    <option value="VIRTUAL">Video Consultation (Auto Meeting Link)</option>
                  </select>
                </div>

                <div className="form-group">
                  <label>Visit Notes (Optional)</label>
                  <input
                    type="text"
                    value={walkInForm.reason}
                    onChange={(e) => setWalkInForm({ ...walkInForm, reason: e.target.value })}
                    placeholder="Walk-in consultation"
                  />
                </div>

                <div style={{ display: 'flex', gap: '10px', justifyContent: 'flex-end' }}>
                  <button
                    type="button"
                    className="btn btn-outline"
                    onClick={() => setWalkInOpen(false)}
                  >
                    Cancel
                  </button>
                  <button type="submit" className="btn btn-primary" disabled={submittingWalkIn}>
                    {submittingWalkIn ? 'Adding...' : 'Add & Check In'}
                  </button>
                </div>
              </form>
            )}
          </div>
        </div>
      )}

      {/* Post-Visit Completion Summary Modal */}
      {completeTarget && (
        <div className="modal-backdrop">
          <div className="modal-card">
            <h3 className="edoc-panel-title">
              Complete Visit — {completeTarget.customerName} ({completeTarget.tokenCode})
            </h3>
            <p className="text-muted" style={{ marginTop: '4px', marginBottom: '14px' }}>
              Optional: record post-visit advice and a follow-up window for the customer&apos;s receipt &amp; history.
            </p>
            <form onSubmit={handleConfirmComplete} className="form-stack">
              <div className="form-group">
                <label>Post-Visit Summary / Next Steps (Optional)</label>
                <textarea
                  rows="3"
                  maxLength={2000}
                  value={completionNotes}
                  onChange={(e) => setCompletionNotes(e.target.value)}
                  placeholder="e.g. Prescribed rest for 3 days; review blood test on follow-up"
                />
              </div>
              <div className="form-group">
                <label>Suggested Follow-Up After (Days, Optional)</label>
                <input
                  type="number"
                  min={1}
                  max={365}
                  value={followUpSuggestedDays}
                  onChange={(e) => setFollowUpSuggestedDays(e.target.value)}
                  placeholder="e.g. 14"
                />
              </div>
              <div style={{ display: 'flex', gap: '10px', justifyContent: 'flex-end' }}>
                <button type="button" className="btn btn-outline" onClick={() => setCompleteTarget(null)}>
                  Cancel
                </button>
                <button type="submit" className="btn btn-success" disabled={busyId === completeTarget.appointmentId}>
                  <CheckCircle2 size={15} /> Confirm Completion
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Queue Transfer Modal */}
      {transferTarget && (
        <div className="modal-backdrop">
          <div className="modal-card">
            <h3 className="edoc-panel-title">
              <ArrowRightLeft size={17} style={{ verticalAlign: 'middle', marginRight: '6px' }} />
              Transfer Queue Ticket ({transferTarget.tokenCode})
            </h3>
            <p className="text-muted" style={{ marginTop: '4px', marginBottom: '14px' }}>
              Move <strong>{transferTarget.patientName || transferTarget.customerName}</strong> ({transferTarget.bookingReference}) to an available peer provider and notify them automatically.
            </p>
            {peerProviders.length === 0 ? (
              <div>
                <p className="text-muted">No other active providers are available to transfer right now.</p>
                <div style={{ marginTop: '14px', textAlign: 'right' }}>
                  <button type="button" className="btn btn-outline" onClick={() => setTransferTarget(null)}>
                    Close
                  </button>
                </div>
              </div>
            ) : (
              <form onSubmit={handleConfirmTransfer} className="form-stack">
                <div className="form-group">
                  <label>Select Receiving Provider</label>
                  <select
                    value={transferProviderId}
                    onChange={(e) => setTransferProviderId(e.target.value)}
                    required
                  >
                    {peerProviders.map((p) => (
                      <option key={p.id} value={p.id}>
                        {p.fullName} — {p.specialization}
                        {p.branchName ? ` (${p.branchName})` : ''}
                      </option>
                    ))}
                  </select>
                </div>
                <div className="form-group">
                  <label>Transfer Reason (Optional)</label>
                  <input
                    type="text"
                    maxLength={255}
                    value={transferReason}
                    onChange={(e) => setTransferReason(e.target.value)}
                    placeholder="e.g. Balancing wait time / specialist reassignment"
                  />
                </div>
                <div style={{ display: 'flex', gap: '10px', justifyContent: 'flex-end' }}>
                  <button type="button" className="btn btn-outline" onClick={() => setTransferTarget(null)}>
                    Cancel
                  </button>
                  <button type="submit" className="btn btn-primary" disabled={submittingTransfer}>
                    <ArrowRightLeft size={14} /> {submittingTransfer ? 'Transferring...' : 'Confirm Transfer'}
                  </button>
                </div>
              </form>
            )}
          </div>
        </div>
      )}

      {/* Instant Walk-In Digital QR Pass */}
      <DigitalPassModal
        appointment={walkInPass}
        statusBanner={
          walkInPass
            ? `Walk-in checked in! Hand or share Token ${walkInPass.tokenCode || `#${walkInPass.tokenNumber}`} with ${walkInPass.customerName}.`
            : ''
        }
        onClose={() => setWalkInPass(null)}
      />
    </DashboardLayout>
  );
}
