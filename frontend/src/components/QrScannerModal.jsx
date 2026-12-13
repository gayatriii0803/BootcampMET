import { useEffect, useRef, useState } from 'react';
import jsQR from 'jsqr';
import {
  AlertCircle,
  Camera,
  CameraOff,
  CheckCircle2,
  ImagePlus,
  QrCode,
  X,
} from 'lucide-react';
import { qrScanCheckInApi } from '../api/queueApi';
import { DigitalPassCard } from './DigitalPassModal';

export default function QrScannerModal({ open, onClose, onCheckInSuccess }) {
  const videoRef = useRef(null);
  const canvasRef = useRef(null);
  const streamRef = useRef(null);
  const rafRef = useRef(null);

  const [cameraActive, setCameraActive] = useState(false);
  const [manualPayload, setManualPayload] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [scanResult, setScanResult] = useState(null);

  const stopCamera = () => {
    if (rafRef.current) {
      cancelAnimationFrame(rafRef.current);
      rafRef.current = null;
    }
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    }
    setCameraActive(false);
  };

  useEffect(() => {
    if (!open) {
      stopCamera();
      setError('');
      setScanResult(null);
      setManualPayload('');
    }
    return () => stopCamera();
  }, [open]);

  const processQrPayload = async (payloadText) => {
    const clean = (payloadText || '').trim();
    if (!clean || submitting) return;

    stopCamera();
    setSubmitting(true);
    setError('');
    setScanResult(null);
    try {
      const res = await qrScanCheckInApi(clean);
      setScanResult(res.data);
      onCheckInSuccess?.(res.data);
    } catch (err) {
      setError(
        err.response?.data?.message ||
          'QR check-in failed. Verify the pass belongs to your schedule today.'
      );
    } finally {
      setSubmitting(false);
    }
  };

  const startCamera = async () => {
    setError('');
    setScanResult(null);
    if (!navigator.mediaDevices?.getUserMedia) {
      setError('Camera API is unavailable in this browser. Upload a QR image or paste the QR payload below.');
      return;
    }

    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: 'environment' },
      });
      streamRef.current = stream;
      setCameraActive(true);

      const scanFrame = () => {
        const video = videoRef.current;
        const canvas = canvasRef.current;
        if (!video || !canvas || !streamRef.current) return;

        if (video.readyState === video.HAVE_ENOUGH_DATA) {
          canvas.width = video.videoWidth;
          canvas.height = video.videoHeight;
          const ctx = canvas.getContext('2d', { willReadFrequently: true });
          ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
          const imageData = ctx.getImageData(0, 0, canvas.width, canvas.height);
          const code = jsQR(imageData.data, imageData.width, imageData.height);
          if (code?.data) {
            processQrPayload(code.data);
            return;
          }
        }
        rafRef.current = requestAnimationFrame(scanFrame);
      };

      setTimeout(() => {
        if (videoRef.current && streamRef.current) {
          videoRef.current.srcObject = streamRef.current;
          videoRef.current.play().catch(() => {});
          rafRef.current = requestAnimationFrame(scanFrame);
        }
      }, 60);
    } catch {
      setError(
        'Could not access webcam permission. You can upload the downloaded QR PNG image or paste the QR payload instead.'
      );
      stopCamera();
    }
  };

  const handleFileUpload = (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;

    setError('');
    setScanResult(null);
    const img = new Image();
    const objectUrl = URL.createObjectURL(file);
    img.onload = () => {
      const canvas = canvasRef.current || document.createElement('canvas');
      canvas.width = img.width;
      canvas.height = img.height;
      const ctx = canvas.getContext('2d', { willReadFrequently: true });
      ctx.drawImage(img, 0, 0);
      const imageData = ctx.getImageData(0, 0, canvas.width, canvas.height);
      const code = jsQR(imageData.data, imageData.width, imageData.height);
      URL.revokeObjectURL(objectUrl);

      if (code?.data) {
        processQrPayload(code.data);
      } else {
        setError('No readable QR code was found in that image. Try a clearer QR PNG or manual entry.');
      }
    };
    img.onerror = () => {
      URL.revokeObjectURL(objectUrl);
      setError('Could not load the selected image file.');
    };
    img.src = objectUrl;
  };

  if (!open) return null;

  return (
    <div className="modal-backdrop">
      <div className="modal-card" style={{ maxWidth: '680px' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '12px' }}>
          <div>
            <h3 className="edoc-panel-title" style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
              <QrCode size={18} /> QR Code Appointment Check-In
            </h3>
            <p className="text-muted" style={{ fontSize: '0.84rem', marginTop: '2px' }}>
              Scan with camera, upload a customer&apos;s downloaded QR PNG, or verify QR code token
            </p>
          </div>
          <button type="button" className="btn btn-outline btn-sm" onClick={onClose}>
            <X size={15} /> Close
          </button>
        </div>

        <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap', marginBottom: '14px' }}>
          {!cameraActive ? (
            <button type="button" className="btn btn-primary btn-sm" onClick={startCamera}>
              <Camera size={15} /> Start Camera Scan
            </button>
          ) : (
            <button type="button" className="btn btn-danger-outline btn-sm" onClick={stopCamera}>
              <CameraOff size={15} /> Stop Camera
            </button>
          )}

          <label className="btn btn-outline btn-sm" style={{ cursor: 'pointer' }}>
            <ImagePlus size={15} /> Scan Uploaded QR Image
            <input
              type="file"
              accept="image/*"
              onChange={handleFileUpload}
              style={{ display: 'none' }}
            />
          </label>
        </div>

        {cameraActive && (
          <div className="qr-video-wrap">
            <video ref={videoRef} playsInline muted className="qr-video-preview" />
            <p className="text-muted" style={{ fontSize: '0.78rem', marginTop: '6px', textAlign: 'center' }}>
              Point the customer&apos;s QR code inside the camera frame...
            </p>
          </div>
        )}
        <canvas ref={canvasRef} style={{ display: 'none' }} />

        <form
          onSubmit={(e) => {
            e.preventDefault();
            processQrPayload(manualPayload);
          }}
          style={{ display: 'flex', gap: '8px', marginBottom: '14px', flexWrap: 'wrap' }}
        >
          <input
            type="text"
            value={manualPayload}
            onChange={(e) => setManualPayload(e.target.value)}
            placeholder="Paste scanned QR token (e.g. T9QR:...)"
            style={{
              flex: 1,
              minWidth: '220px',
              padding: '9px 12px',
              borderRadius: '8px',
              border: '1px solid var(--border-color)',
            }}
          />
          <button type="submit" className="btn btn-soft-primary btn-sm" disabled={submitting}>
            <CheckCircle2 size={15} /> {submitting ? 'Verifying...' : 'Verify QR Pass'}
          </button>
        </form>

        {error && (
          <div className="alert alert-danger" style={{ marginBottom: '12px' }}>
            <AlertCircle size={16} />
            <span>{error}</span>
          </div>
        )}

        {scanResult && (
          <div style={{ marginTop: '10px' }}>
            <DigitalPassCard
              appointment={scanResult.appointment}
              statusBanner={scanResult.statusMessage}
              showCalendarButton={false}
              compact
            />
          </div>
        )}
      </div>
    </div>
  );
}
