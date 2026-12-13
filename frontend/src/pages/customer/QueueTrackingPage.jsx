import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Clock,
  RefreshCw,
  Users,
  MapPin,
  Search,
  Activity,
  AlertCircle,
  Radio,
  Info,
  BellRing,
  PauseCircle,
  Video,
  ExternalLink,
} from 'lucide-react';
import DashboardLayout from '../../components/DashboardLayout';
import StatusBadge from '../../components/StatusBadge';
import EmptyState from '../../components/EmptyState';
import { customerNavItems } from '../../components/navConfig';
import { getMyQueueTrackingApi } from '../../api/queueApi';
import { useQueueRealtime } from '../../hooks/useQueueRealtime';

const STEPS = ['BOOKED', 'CHECKED_IN', 'SERVING', 'COMPLETED'];

export default function QueueTrackingPage() {
  const [entries, setEntries] = useState([]);
  const [liveSync, setLiveSync] = useState(true);
  const [turnAlerts, setTurnAlerts] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const notifiedTurnRef = useRef(new Set());

  const triggerChimeAndDesktopAlert = (item) => {
    const key = `${item.appointmentId}:${item.status}:${item.peopleAhead}`;
    if (notifiedTurnRef.current.has(key)) return;
    notifiedTurnRef.current.add(key);

    try {
      const AudioCtx = window.AudioContext || window.webkitAudioContext;
      if (AudioCtx) {
        const ctx = new AudioCtx();
        const osc = ctx.createOscillator();
        const gain = ctx.createGain();
        osc.type = 'sine';
        osc.frequency.setValueAtTime(880, ctx.currentTime);
        gain.gain.setValueAtTime(0.08, ctx.currentTime);
        osc.connect(gain);
        gain.connect(ctx.destination);
        osc.start();
        osc.stop(ctx.currentTime + 0.18);
      }
    } catch {
      // Ignore WebAudio restrictions
    }

    if (typeof Notification !== 'undefined' && Notification.permission === 'granted') {
      new Notification('QueueFlow — Your Turn Is Near!', {
        body:
          item.status === 'SERVING' || item.status === 'IN_PROGRESS'
            ? `Token ${item.tokenCode} is NOW SERVING with ${item.providerName}!`
            : `Token ${item.tokenCode}: Only ${item.peopleAhead ?? 0} ahead of you at ${item.providerName}.`,
      });
    }
  };

  const toggleTurnAlerts = async () => {
    if (!turnAlerts && typeof Notification !== 'undefined' && Notification.permission === 'default') {
      await Notification.requestPermission();
    }
    setTurnAlerts((prev) => !prev);
  };

  const loadQueue = async (silent = false) => {
    if (!silent) setLoading(true);
    setError('');
    try {
      const res = await getMyQueueTrackingApi();
      const list = res.data || [];
      setEntries(list);
      if (turnAlerts) {
        list.forEach((item) => {
          const isServing = item.status === 'SERVING' || item.status === 'IN_PROGRESS';
          if (isServing || (item.peopleAhead != null && item.peopleAhead <= 1)) {
            triggerChimeAndDesktopAlert(item);
          }
        });
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load live queue status');
    } finally {
      if (!silent) setLoading(false);
    }
  };

  useEffect(() => {
    loadQueue();
  }, []);

  // Instant WebSocket/SSE push updates + 20s fallback sync
  useQueueRealtime(() => loadQueue(true), liveSync);

  useEffect(() => {
    if (!liveSync) return;
    const timer = setInterval(() => loadQueue(true), 20000);
    return () => clearInterval(timer);
  }, [liveSync]);

  const resolveStepIndex = (status) => {
    if (status === 'WAITING') return 1;
    if (status === 'IN_PROGRESS' || status === 'SERVING') return 2;
    return Math.max(0, STEPS.indexOf(status));
  };

  return (
    <DashboardLayout
      title="Live Queue Tracking"
      subtitle="Real-time queue position, currently serving token, and smart waiting time prediction"
      navItems={customerNavItems}
    >
      <div className="card table-header-bar">
        <div className="meta-row">
          <Activity size={16} />
          <span>
            Smart ETA: <strong>People Ahead × Blended Historical Service Duration</strong>
          </span>
        </div>
        <div style={{ display: 'flex', alignItems: 'center', gap: '12px', flexWrap: 'wrap' }}>
          <span className={`badge ${liveSync ? 'badge-success' : 'badge-warning'}`}>
            <Radio size={12} /> {liveSync ? 'Live Sync Active' : 'Paused'}
          </span>
          <label className="checkbox-inline">
            <input
              type="checkbox"
              checked={liveSync}
              onChange={(e) => setLiveSync(e.target.checked)}
            />
            <span>Auto-sync</span>
          </label>
          <button
            type="button"
            className={`btn btn-sm ${turnAlerts ? 'btn-primary' : 'btn-outline'}`}
            onClick={toggleTurnAlerts}
          >
            <BellRing size={14} /> {turnAlerts ? 'Turn Alerts On' : 'Enable Turn Alerts'}
          </button>
          <button type="button" className="btn btn-outline btn-sm" onClick={() => loadQueue()}>
            <RefreshCw size={14} />
            Refresh Now
          </button>
        </div>
      </div>

      {error && (
        <div className="alert alert-danger" style={{ marginTop: '16px' }}>
          <AlertCircle size={16} />
          <span>{error}</span>
        </div>
      )}

      {loading ? (
        <div className="card" style={{ marginTop: '20px' }}>
          <p className="text-muted">Calculating live queue positions...</p>
        </div>
      ) : entries.length === 0 ? (
        <div style={{ marginTop: '20px' }}>
          <EmptyState
            icon={Clock}
            title="No active queue appointments"
            description="Book an upcoming appointment with a provider to track your live queue position and smart ETA."
            action={
              <Link to="/customer/providers" className="btn btn-primary">
                <Search size={16} />
                Browse Providers
              </Link>
            }
          />
        </div>
      ) : (
        <div className="queue-list" style={{ marginTop: '20px' }}>
          {entries.map((item) => {
            const activeStepIndex = resolveStepIndex(item.status);
            const isServingNow = item.status === 'SERVING' || item.status === 'IN_PROGRESS';
            const tokenLabel =
              item.tokenCode ||
              (item.tokenNumber != null ? `A${String(item.tokenNumber).padStart(3, '0')}` : '-');
            const servingLabel =
              item.currentlyServingTokenCode ||
              (item.currentlyServingToken != null
                ? `Token A${String(item.currentlyServingToken).padStart(3, '0')}`
                : 'Waiting');

            return (
              <div key={item.appointmentId} className="card queue-card">
                <div className="appt-card-top">
                  <div>
                    <div className="appt-ref-row">
                      <span className="ref-chip">{item.bookingReference}</span>
                      <span className="token-chip">Your Token: {tokenLabel}</span>
                      {item.queuePriority && item.queuePriority !== 'NORMAL' && (
                        <span
                          className={`badge ${
                            item.queuePriority === 'EMERGENCY' ? 'badge-danger' : 'badge-warning'
                          }`}
                        >
                          {item.queuePriority}
                        </span>
                      )}
                      {item.visitMode === 'VIRTUAL' && (
                        <span className="badge badge-info">
                          <Video size={12} /> Video Visit
                        </span>
                      )}
                      {item.patientName && (
                        <span className="badge badge-brand">
                          For: {item.patientName}
                          {item.patientRelationship ? ` (${item.patientRelationship})` : ''}
                        </span>
                      )}
                    </div>
                    <h3 style={{ marginTop: '10px' }}>
                      {item.providerName} — {item.specialization}
                    </h3>
                    <p className="text-muted" style={{ marginTop: '4px' }}>
                      {item.slotDate} • {item.startTime?.slice(0, 5)} – {item.endTime?.slice(0, 5)} •{' '}
                      <MapPin size={13} style={{ verticalAlign: 'middle' }} />{' '}
                      {item.clinicOrLocation || 'Main Center'}
                    </p>
                  </div>
                  <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'flex-end', gap: '8px' }}>
                    <StatusBadge status={item.status} />
                    {item.visitMode === 'VIRTUAL' && item.meetingUrl && (
                      <a
                        href={item.meetingUrl}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="btn btn-success btn-sm"
                      >
                        <Video size={14} /> Join Video Call <ExternalLink size={12} />
                      </a>
                    )}
                  </div>
                </div>

                {item.queuePaused && (
                  <div className="alert alert-danger" style={{ marginTop: '12px' }}>
                    <PauseCircle size={16} />
                    <span>
                      <strong>Queue Temporarily Paused:</strong>{' '}
                      {item.queuePauseMessage || 'Provider will resume shortly.'}
                    </span>
                  </div>
                )}

                <div className="queue-metrics-grid">
                  <div className="mini-stat">
                    <span className="mini-label">Queue Position</span>
                    <strong className="mini-value">
                      #{item.queuePosition ?? '-'}{' '}
                      <small className="text-muted">/ {item.totalInQueue}</small>
                    </strong>
                  </div>
                  <div className="mini-stat">
                    <span className="mini-label">People Ahead</span>
                    <strong className="mini-value">
                      <Users size={16} style={{ verticalAlign: 'middle', marginRight: '4px' }} />
                      {item.peopleAhead ?? 0}
                    </strong>
                  </div>
                  <div className="mini-stat">
                    <span className="mini-label">Predicted Start Window</span>
                    <strong className="mini-value text-success">
                      {isServingNow
                        ? 'Your Turn Now!'
                        : item.estimatedWaitMinMinutes != null && item.estimatedWaitMaxMinutes != null
                          ? `${item.estimatedWaitMinMinutes}–${item.estimatedWaitMaxMinutes} mins`
                          : `${item.estimatedWaitMinutes} mins`}
                    </strong>
                  </div>
                  <div className="mini-stat">
                    <span className="mini-label">Currently Serving</span>
                    <strong className="mini-value">{servingLabel}</strong>
                  </div>
                </div>

                {item.predictionWindowText && (
                  <div
                    className="alert alert-success"
                    style={{ marginTop: '12px', marginBottom: '4px', justifyContent: 'space-between', flexWrap: 'wrap', gap: '8px' }}
                  >
                    <span>
                      <strong>{item.predictionWindowText}</strong>
                    </span>
                    {item.predictionConfidence && (
                      <span className="badge badge-info">
                        Confidence: {item.predictionConfidence} ({item.historicalSampleCount || 0} visits)
                      </span>
                    )}
                  </div>
                )}

                <div className="queue-estimate-note">
                  <Info size={14} style={{ flexShrink: 0 }} />
                  <span>
                    {item.estimatedWaitNote ||
                      `Estimated wait time is updated dynamically based on ${item.peopleAhead ?? 0} people ahead.`}
                    {item.lastUpdatedAt && (
                      <>
                        {' '}
                        • Last updated:{' '}
                        <strong>{new Date(item.lastUpdatedAt).toLocaleTimeString()}</strong>
                      </>
                    )}
                  </span>
                </div>

                <div className="progress-steps">
                  {STEPS.map((step, idx) => (
                    <div
                      key={step}
                      className={`progress-step ${idx <= activeStepIndex ? 'progress-step-done' : ''}`}
                    >
                      <span className="step-dot">{idx + 1}</span>
                      <span className="step-label">{step.replace('_', ' ')}</span>
                    </div>
                  ))}
                </div>
              </div>
            );
          })}
        </div>
      )}
    </DashboardLayout>
  );
}
