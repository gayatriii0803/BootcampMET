import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { MonitorPlay, RefreshCw, ArrowLeft, Clock, MapPin, Volume2, VolumeX, Moon, Sun, PauseCircle, QrCode } from 'lucide-react';
import StatusBadge from '../../components/StatusBadge';
import { getProvidersApi } from '../../api/providerApi';
import { getPublicQueueBoardApi } from '../../api/queueApi';
import { getIotDisplayFeedApi } from '../../api/intelligenceApi';
import { useAuth } from '../../context/AuthContext';
import { useQueueRealtime } from '../../hooks/useQueueRealtime';
import { applyTheme, getInitialTheme } from '../../utils/theme';

export default function PublicQueueBoardPage() {
  const { isAuthenticated, user, getDashboardPath } = useAuth();
  const [providers, setProviders] = useState([]);
  const [selectedProviderId, setSelectedProviderId] = useState('');
  const [board, setBoard] = useState(null);
  const [iotFeed, setIotFeed] = useState(null);
  const [voiceEnabled, setVoiceEnabled] = useState(false);
  const [theme, setTheme] = useState(getInitialTheme);
  const [loading, setLoading] = useState(true);
  const lastAnnouncedRef = useRef('');

  useEffect(() => {
    applyTheme(theme);
  }, [theme]);

  useEffect(() => {
    const loadProviders = async () => {
      try {
        const res = await getProvidersApi();
        const list = res.data || [];
        setProviders(list);
        if (list.length > 0) {
          setSelectedProviderId(String(list[0].id));
        } else {
          setLoading(false);
        }
      } catch {
        setLoading(false);
      }
    };
    loadProviders();
  }, []);

  const loadBoard = async (provId = selectedProviderId) => {
    if (!provId) return;
    setLoading(true);
    try {
      const [res, iotRes] = await Promise.all([
        getPublicQueueBoardApi(provId),
        getIotDisplayFeedApi().catch(() => ({ data: null })),
      ]);
      const nextBoard = res.data;
      setBoard(nextBoard);
      setIotFeed(iotRes.data);

      const servingTok = nextBoard?.currentlyServingTokenCode || (nextBoard?.currentlyServingToken ? `A${String(nextBoard.currentlyServingToken).padStart(3, '0')}` : '');
      const key = `${provId}:${servingTok}`;
      if (voiceEnabled && servingTok && lastAnnouncedRef.current !== key && 'speechSynthesis' in window) {
        lastAnnouncedRef.current = key;
        try {
          window.speechSynthesis.cancel();
          const utter = new SpeechSynthesisUtterance(
            `Token ${servingTok}, please proceed to ${nextBoard.providerName}`
          );
          window.speechSynthesis.speak(utter);
        } catch {
          // Ignore TTS errors on restricted browsers
        }
      }
    } catch {
      setBoard(null);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (!selectedProviderId) return;
    loadBoard(selectedProviderId);
    const timer = setInterval(() => loadBoard(selectedProviderId), 15000);
    return () => clearInterval(timer);
  }, [selectedProviderId]);

  useQueueRealtime(
    () => {
      if (selectedProviderId) loadBoard(selectedProviderId);
    },
    Boolean(selectedProviderId)
  );

  return (
    <div className="tv-board-shell">
      <div className="container">
        <div className="table-header-bar" style={{ marginBottom: '20px' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
            <div className="brand-icon">
              <MonitorPlay size={20} />
            </div>
            <div>
              <h1 className="page-title">Live Queue Display Board</h1>
              <p className="page-subtitle">Auto-updates every 10 seconds for waiting rooms & kiosks</p>
            </div>
          </div>

          <div style={{ display: 'flex', gap: '10px', alignItems: 'center', flexWrap: 'wrap' }}>
            <select
              className="compact-input"
              value={selectedProviderId}
              onChange={(e) => setSelectedProviderId(e.target.value)}
            >
              {providers.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.fullName} ({p.specialization})
                </option>
              ))}
            </select>
            <button
              type="button"
              className={`btn btn-sm ${voiceEnabled ? 'btn-primary' : 'btn-outline'}`}
              onClick={() => setVoiceEnabled((v) => !v)}
              title="Toggle spoken Call-Next token announcements for reception TVs"
            >
              {voiceEnabled ? <Volume2 size={14} /> : <VolumeX size={14} />}
              {voiceEnabled ? 'Audio On' : 'Audio Muted'}
            </button>
            <button
              type="button"
              className="btn btn-outline btn-sm"
              onClick={() => setTheme((prev) => (prev === 'dark' ? 'light' : 'dark'))}
              title="Toggle Waiting Room TV Dark Mode"
            >
              {theme === 'dark' ? <Sun size={14} /> : <Moon size={14} />}
              {theme === 'dark' ? 'Light' : 'Dark'}
            </button>
            <Link to="/kiosk" className="btn btn-outline btn-sm">
              <QrCode size={14} /> Kiosk
            </Link>
            <button type="button" className="btn btn-outline btn-sm" onClick={() => loadBoard()}>
              <RefreshCw size={14} /> Refresh
            </button>
            <Link
              to={isAuthenticated && user ? getDashboardPath(user.role) : '/'}
              className="btn btn-primary btn-sm"
            >
              <ArrowLeft size={14} /> Back
            </Link>
          </div>
        </div>

        {loading && !board ? (
          <div className="card">
            <p className="text-muted">Loading live display board...</p>
          </div>
        ) : !board ? (
          <div className="card">
            <p className="text-muted">Select a provider to view today&apos;s live queue.</p>
          </div>
        ) : (
          <>
            {board.queuePaused && (
              <div className="alert alert-danger" style={{ marginBottom: '16px' }}>
                <PauseCircle size={18} />
                <span>
                  <strong>QUEUE PAUSED:</strong>{' '}
                  {board.queuePauseMessage || 'Provider will resume calling tokens shortly.'}
                </span>
              </div>
            )}

            <div className="tv-serving-banner">
              <div>
                <span style={{ opacity: 0.9, fontSize: '0.9rem' }}>
                  {board.providerName} • {board.specialization}
                </span>
                <div className="tv-token-huge">
                  {board.currentlyServingTokenCode || board.currentlyServingToken
                    ? `Now Serving: Token ${
                        board.currentlyServingTokenCode || `#${board.currentlyServingToken}`
                      }`
                    : 'Waiting for Next Token'}
                </div>
                {(() => {
                  const activeLane = (iotFeed?.lanes || []).find((l) => String(l.providerId) === String(selectedProviderId));
                  const nextTok = activeLane?.nextTokenCode;
                  return (
                    <p style={{ opacity: 0.95, marginTop: '6px', fontWeight: 600 }}>
                      {nextTok ? `Next Token Called / Up Next: ${nextTok}` : activeLane?.announcementText || ''}
                    </p>
                  );
                })()}
                <p style={{ opacity: 0.9, marginTop: '6px' }}>
                  <MapPin size={14} style={{ verticalAlign: 'middle' }} />{' '}
                  {board.clinicOrLocation || 'Main Center'} • <Clock size={14} style={{ verticalAlign: 'middle' }} />{' '}
                  Avg. {board.effectiveServiceMinutes || board.avgServiceMinutes} mins / visit
                </p>
              </div>
              <div style={{ textAlign: 'right' }}>
                <div style={{ fontSize: '0.85rem', opacity: 0.85 }}>Total Active in Queue</div>
                <div style={{ fontSize: '2.4rem', fontWeight: 800 }}>{board.waitingCount}</div>
              </div>
            </div>

            <div className="card" style={{ marginTop: '20px' }}>
              <h3 className="edoc-panel-title">Upcoming Queue ({board.date})</h3>
              {board.entries.length === 0 ? (
                <p className="text-muted" style={{ marginTop: '12px' }}>
                  No active tokens in the queue for today.
                </p>
              ) : (
                <div className="table-wrap">
                  <table className="data-table edoc-table">
                    <thead>
                      <tr>
                        <th>Pos</th>
                        <th>Token</th>
                        <th>Visitor</th>
                        <th>Slot Time</th>
                        <th>Est. Wait</th>
                        <th>Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      {board.entries.map((item) => (
                        <tr key={item.bookingReference}>
                          <td>
                            <strong>#{item.queuePosition}</strong>
                          </td>
                          <td>
                            <span className="token-chip">Token #{item.tokenNumber}</span>
                          </td>
                          <td>
                            <strong>{item.displayName}</strong>
                          </td>
                          <td>{item.startTime?.slice(0, 5)}</td>
                          <td>
                            {item.status === 'IN_PROGRESS' || item.status === 'SERVING'
                              ? 'Now Serving'
                              : `${item.estimatedWaitMinutes} mins`}
                          </td>
                          <td>
                            <StatusBadge status={item.status} />
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          </>
        )}
      </div>
    </div>
  );
}
