import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import jsQR from 'jsqr';
import {
  ArrowLeft,
  CalendarCheck2,
  Camera,
  CheckCircle2,
  AlertCircle,
  Clock,
  Hash,
  Moon,
  QrCode,
  RefreshCw,
  Smartphone,
  Sun,
} from 'lucide-react';
import { kioskCheckInApi } from '../../api/queueApi';
import { applyTheme, getInitialTheme } from '../../utils/theme';
import StatusBadge from '../../components/StatusBadge';

export default function KioskCheckInPage() {
  const [tab, setTab] = useState('ref');
  const [bookingReference, setBookingReference] = useState('');
  const [phone, setPhone] = useState('');
  const [qrPayload, setQrPayload] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [result, setResult] = useState(null);
  const [error, setError] = useState('');
  const [cameraActive, setCameraActive] = useState(false);
  const [theme, setTheme] = useState(getInitialTheme);

  const videoRef = useRef(null);
  const canvasRef = useRef(null);
  const streamRef = useRef(null);
  const rafRef = useRef(null);

  useEffect(() => {
    applyTheme(theme);
  }, [theme]);

  const stopCamera = () => {
    if (rafRef.current) cancelAnimationFrame(rafRef.current);
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    }
    setCameraActive(false);
  };

  useEffect(() => {
    return () => stopCamera();
  }, []);

  const submitKioskCheckIn = async (payload) => {
    setSubmitting(true);
    setError('');
    setResult(null);
    try {
      const res = await kioskCheckInApi(payload);
      setResult(res.data);
      stopCamera();
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to check in with those details.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleFormSubmit = (e) => {
    e.preventDefault();
    if (tab === 'ref') {
      submitKioskCheckIn({ bookingReference: bookingReference.trim() });
    } else if (tab === 'phone') {
      submitKioskCheckIn({ phone: phone.trim() });
    } else {
      submitKioskCheckIn({ qrPayload: qrPayload.trim() });
    }
  };

  const scanFrame = () => {
    const video = videoRef.current;
    const canvas = canvasRef.current;
    if (!video || !canvas || video.readyState !== 4) {
      rafRef.current = requestAnimationFrame(scanFrame);
      return;
    }
    canvas.width = video.videoWidth;
    canvas.height = video.videoHeight;
    const ctx = canvas.getContext('2d');
    ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
    const imgData = ctx.getImageData(0, 0, canvas.width, canvas.height);
    const code = jsQR(imgData.data, imgData.width, imgData.height);
    if (code?.data) {
      setQrPayload(code.data);
      submitKioskCheckIn({ qrPayload: code.data });
      return;
    }
    rafRef.current = requestAnimationFrame(scanFrame);
  };

  const startCamera = async () => {
    setError('');
    if (!navigator?.mediaDevices?.getUserMedia) {
      setError('Camera access is not supported in this browser.');
      return;
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
      streamRef.current = stream;
      if (videoRef.current) {
        videoRef.current.srcObject = stream;
        await videoRef.current.play();
      }
      setCameraActive(true);
      rafRef.current = requestAnimationFrame(scanFrame);
    } catch {
      setError('Could not access camera. You can upload a QR image or paste the QR payload instead.');
    }
  };

  const handleReset = () => {
    setResult(null);
    setError('');
    setBookingReference('');
    setPhone('');
    setQrPayload('');
  };

  return (
    <div className="tv-board-shell" style={{ minHeight: '100vh', padding: '28px 0' }}>
      <div className="container" style={{ maxWidth: '760px' }}>
        <div className="table-header-bar" style={{ marginBottom: '22px' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
            <div className="brand-icon">
              <CalendarCheck2 size={20} />
            </div>
            <div>
              <h1 className="page-title">QueueFlow Self Check-In Kiosk</h1>
              <p className="page-subtitle">Instant lobby check-in without login — scan QR, enter Ref ID, or Mobile</p>
            </div>
          </div>

          <div style={{ display: 'flex', gap: '8px', alignItems: 'center' }}>
            <button
              type="button"
              className="btn btn-outline btn-sm"
              onClick={() => setTheme((prev) => (prev === 'dark' ? 'light' : 'dark'))}
              title="Toggle Dark / Light Kiosk Theme"
            >
              {theme === 'dark' ? <Sun size={15} /> : <Moon size={15} />}
            </button>
            <Link to="/live-queue" className="btn btn-outline btn-sm">
              Queue TV
            </Link>
            <Link to="/" className="btn btn-primary btn-sm">
              <ArrowLeft size={14} /> Home
            </Link>
          </div>
        </div>

        <div className="card" style={{ padding: '28px' }}>
          {result ? (
            <div style={{ textAlign: 'center' }}>
              <span className="badge badge-success" style={{ fontSize: '0.9rem', padding: '6px 14px' }}>
                <CheckCircle2 size={16} /> Check-In Confirmed
              </span>
              <h2 style={{ marginTop: '14px', fontSize: '1.6rem' }}>{result.statusMessage}</h2>

              <div
                style={{
                  margin: '22px auto',
                  maxWidth: '380px',
                  padding: '22px',
                  borderRadius: '14px',
                  border: '2px dashed var(--brand-primary)',
                  background: 'var(--brand-soft-bg)',
                }}
              >
                <div className="text-muted" style={{ fontSize: '0.82rem' }}>YOUR LIVE QUEUE TOKEN</div>
                <div style={{ fontSize: '3rem', fontWeight: 800, color: 'var(--brand-primary)', lineHeight: 1.1 }}>
                  {result.tokenCode}
                </div>
                <div style={{ marginTop: '10px', fontWeight: 600 }}>
                  {result.providerName} • {result.specialization}
                </div>
                <div className="text-muted" style={{ fontSize: '0.85rem', marginTop: '4px' }}>
                  Ref: {result.bookingReference} • Slot: {result.startTime?.slice(0, 5)}
                </div>
                <div style={{ marginTop: '14px', display: 'flex', justifyContent: 'center', gap: '12px', flexWrap: 'wrap' }}>
                  <span className="badge badge-brand">Position #{result.queuePosition}</span>
                  <span className="badge badge-success">
                    <Clock size={12} /> Est. {result.estimatedWaitMinutes} mins
                  </span>
                  <StatusBadge status={result.status} />
                </div>
              </div>

              <button type="button" className="btn btn-primary btn-lg" onClick={handleReset}>
                <RefreshCw size={17} /> Check In Another Visitor
              </button>
            </div>
          ) : (
            <>
              <div className="tab-switch" style={{ gridTemplateColumns: 'repeat(3, 1fr)', marginBottom: '20px' }}>
                <button
                  type="button"
                  className={`tab-btn ${tab === 'ref' ? 'tab-btn-active' : ''}`}
                  onClick={() => {
                    setTab('ref');
                    setError('');
                    stopCamera();
                  }}
                >
                  <Hash size={15} style={{ verticalAlign: 'middle', marginRight: '5px' }} /> Booking Ref
                </button>
                <button
                  type="button"
                  className={`tab-btn ${tab === 'phone' ? 'tab-btn-active' : ''}`}
                  onClick={() => {
                    setTab('phone');
                    setError('');
                    stopCamera();
                  }}
                >
                  <Smartphone size={15} style={{ verticalAlign: 'middle', marginRight: '5px' }} /> Mobile Number
                </button>
                <button
                  type="button"
                  className={`tab-btn ${tab === 'qr' ? 'tab-btn-active' : ''}`}
                  onClick={() => {
                    setTab('qr');
                    setError('');
                  }}
                >
                  <QrCode size={15} style={{ verticalAlign: 'middle', marginRight: '5px' }} /> QR Pass
                </button>
              </div>

              {error && (
                <div className="alert alert-danger" style={{ marginBottom: '16px' }}>
                  <AlertCircle size={16} />
                  <span>{error}</span>
                </div>
              )}

              <form onSubmit={handleFormSubmit} className="form-stack">
                {tab === 'ref' && (
                  <div className="form-group">
                    <label>Enter Your Booking Reference (Scheduled Today)</label>
                    <input
                      type="text"
                      value={bookingReference}
                      onChange={(e) => setBookingReference(e.target.value)}
                      placeholder="e.g. T9-20261213-ABCD"
                      required
                    />
                  </div>
                )}

                {tab === 'phone' && (
                  <div className="form-group">
                    <label>Enter Your Registered Mobile Number</label>
                    <input
                      type="tel"
                      value={phone}
                      onChange={(e) => setPhone(e.target.value)}
                      placeholder="e.g. 9876543210"
                      required
                    />
                  </div>
                )}

                {tab === 'qr' && (
                  <div className="form-stack">
                    <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap' }}>
                      <button
                        type="button"
                        className="btn btn-soft-primary btn-sm"
                        onClick={cameraActive ? stopCamera : startCamera}
                      >
                        <Camera size={15} /> {cameraActive ? 'Stop Camera' : 'Open Camera Scanner'}
                      </button>
                    </div>
                    {cameraActive && (
                      <div style={{ textAlign: 'center' }}>
                        <video ref={videoRef} style={{ width: '100%', maxWidth: '340px', borderRadius: '10px' }} muted playsInline />
                        <canvas ref={canvasRef} style={{ display: 'none' }} />
                      </div>
                    )}
                    <div className="form-group">
                      <label>Or Paste / Scan QR Pass Payload</label>
                      <input
                        type="text"
                        value={qrPayload}
                        onChange={(e) => setQrPayload(e.target.value)}
                        placeholder="T9QR:..."
                        required={!cameraActive}
                      />
                    </div>
                  </div>
                )}

                <button type="submit" className="btn btn-primary btn-lg btn-full" disabled={submitting}>
                  <CheckCircle2 size={18} />
                  {submitting ? 'Checking In...' : 'Check In & Issue Live Token'}
                </button>
              </form>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
