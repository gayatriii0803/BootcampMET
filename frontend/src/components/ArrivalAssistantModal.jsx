import { useState } from 'react';
import { Navigation, MapPin, Clock, AlertCircle, ExternalLink, X } from 'lucide-react';
import { estimateArrivalApi } from '../api/intelligenceApi';

export default function ArrivalAssistantModal({ appointment, onClose }) {
  const [manualMinutes, setManualMinutes] = useState('30');
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState(null);
  const [error, setError] = useState('');

  if (!appointment) return null;

  const calculateWithLocation = () => {
    setError('');
    if (!navigator.geolocation) {
      setError('Browser location API is unavailable. Enter your estimated travel minutes below.');
      return;
    }
    setLoading(true);
    navigator.geolocation.getCurrentPosition(
      async (pos) => {
        try {
          const res = await estimateArrivalApi({
            appointmentId: appointment.id,
            originLat: pos.coords.latitude,
            originLng: pos.coords.longitude,
          });
          setResult(res.data);
        } catch (err) {
          setError(err.response?.data?.message || 'Failed to estimate travel time');
        } finally {
          setLoading(false);
        }
      },
      (geoErr) => {
        setLoading(false);
        setError(
          `Location permission declined or unavailable (${geoErr.message}). Use the manual travel-time calculator below.`
        );
      },
      { enableHighAccuracy: false, timeout: 8000 }
    );
  };

  const calculateManual = async (e) => {
    e.preventDefault();
    const mins = parseInt(manualMinutes, 10);
    if (!mins || mins <= 0) {
      setError('Enter valid travel minutes (e.g., 25).');
      return;
    }
    setLoading(true);
    setError('');
    try {
      const res = await estimateArrivalApi({
        appointmentId: appointment.id,
        manualTravelMinutes: mins,
      });
      setResult(res.data);
    } catch (err) {
      setError(err.response?.data?.message || 'Could not compute arrival schedule');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="modal-backdrop">
      <div className="modal-card" style={{ maxWidth: '520px' }}>
        <div className="table-header-bar" style={{ marginBottom: '12px' }}>
          <div>
            <h3 className="edoc-panel-title">
              <Navigation size={16} style={{ verticalAlign: 'middle', marginRight: '6px', color: 'var(--brand-primary)' }} />
              Arrival & Travel Assistant
            </h3>
            <p className="edoc-panel-sub">
              {appointment.bookingReference} • {appointment.slotDate} at {appointment.startTime?.slice(0, 5)}
            </p>
          </div>
          <button type="button" className="btn btn-outline btn-xs" onClick={onClose}>
            <X size={14} />
          </button>
        </div>

        <p className="text-muted" style={{ fontSize: '0.82rem', marginBottom: '14px' }}>
          <MapPin size={13} style={{ verticalAlign: 'middle' }} />{' '}
          Destination: <strong>{appointment.branchName || appointment.clinicOrLocation || 'Main Center'}</strong>
          <br />
          Your location is used once on request and is never stored or tracked in the background.
        </p>

        <div style={{ display: 'flex', flexDirection: 'column', gap: '12px' }}>
          <button
            type="button"
            className="btn btn-primary"
            disabled={loading}
            onClick={calculateWithLocation}
          >
            <Navigation size={15} />
            {loading ? 'Estimating...' : 'Share Current Location Once & Estimate Travel'}
          </button>

          <form onSubmit={calculateManual} style={{ display: 'flex', gap: '8px', alignItems: 'center' }}>
            <input
              type="number"
              min="5"
              max="240"
              value={manualMinutes}
              onChange={(e) => setManualMinutes(e.target.value)}
              placeholder="Travel mins"
              style={{
                width: '120px',
                padding: '8px 10px',
                borderRadius: '8px',
                border: '1px solid var(--border-color)',
              }}
            />
            <button type="submit" className="btn btn-outline" disabled={loading} style={{ flex: 1 }}>
              <Clock size={14} /> Calculate Using Manual Minutes
            </button>
          </form>
        </div>

        {error && (
          <div className="alert alert-danger" style={{ marginTop: '12px' }}>
            <AlertCircle size={15} /> <span>{error}</span>
          </div>
        )}

        {result && (
          <div
            style={{
              marginTop: '16px',
              padding: '14px',
              borderRadius: '10px',
              border: '1px solid var(--border-color)',
              background: result.shouldLeaveNow ? 'var(--warning-soft)' : 'var(--success-soft)',
              color: 'var(--text-primary)',
            }}
          >
            <div style={{ fontWeight: 700, marginBottom: '6px' }}>
              {result.arrivalAdvice}
            </div>
            <div className="text-muted" style={{ fontSize: '0.82rem' }}>
              Estimated duration: <strong>{result.estimatedTravelMinutes} mins</strong>
              {result.distanceKm != null ? ` (~${result.distanceKm} km)` : ''}
              {' '}• Method: {result.estimationMethod.replace(/_/g, ' ')}
            </div>
            <a
              href={result.directionsUrl}
              target="_blank"
              rel="noreferrer"
              className="btn btn-primary btn-sm"
              style={{ marginTop: '10px', display: 'inline-flex' }}
            >
              <ExternalLink size={14} /> Open Directions in Google Maps
            </a>
          </div>
        )}
      </div>
    </div>
  );
}
