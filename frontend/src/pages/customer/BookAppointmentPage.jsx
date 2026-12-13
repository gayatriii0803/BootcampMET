import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  CalendarCheck2,
  CheckCircle2,
  AlertCircle,
  Clock,
  MapPin,
  Ticket,
  Tag,
  Repeat,
  Upload,
  Users,
  Video,
  Building2,
} from 'lucide-react';
import DashboardLayout from '../../components/DashboardLayout';
import StatusBadge from '../../components/StatusBadge';
import { DigitalPassCard } from '../../components/DigitalPassModal';
import { customerNavItems } from '../../components/navConfig';
import { getSlotByIdApi } from '../../api/slotApi';
import { getProviderByIdApi } from '../../api/providerApi';
import { bookAppointmentApi, bookRecurringAppointmentsApi } from '../../api/appointmentApi';
import { getActiveCouponsApi, validateCouponApi } from '../../api/couponApi';
import { getMyDependentsApi } from '../../api/dependentApi';

export default function BookAppointmentPage() {
  const { slotId } = useParams();
  const navigate = useNavigate();

  const [slot, setSlot] = useState(null);
  const [provider, setProvider] = useState(null);
  const [reason, setReason] = useState('');
  const [intakeNotes, setIntakeNotes] = useState('');
  const [selectedServiceId, setSelectedServiceId] = useState('');
  const [promoCode, setPromoCode] = useState('');
  const [activeCoupons, setActiveCoupons] = useState([]);
  const [couponPreview, setCouponPreview] = useState(null);
  const [couponError, setCouponError] = useState('');
  const [attachment, setAttachment] = useState({ name: '', contentType: '', dataUrl: '' });
  const [isRecurring, setIsRecurring] = useState(false);
  const [recurrenceType, setRecurrenceType] = useState('WEEKLY');
  const [occurrences, setOccurrences] = useState(3);
  const [visitMode, setVisitMode] = useState('IN_PERSON');
  const [dependents, setDependents] = useState([]);
  const [selectedDependentId, setSelectedDependentId] = useState('');
  const [recurringResult, setRecurringResult] = useState(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [bookedAppt, setBookedAppt] = useState(null);

  useEffect(() => {
    const loadDetails = async () => {
      setLoading(true);
      setError('');
      try {
        const [slotRes, couponRes, depRes] = await Promise.all([
          getSlotByIdApi(slotId),
          getActiveCouponsApi().catch(() => ({ data: [] })),
          getMyDependentsApi().catch(() => ({ data: [] })),
        ]);
        const slotData = slotRes.data;
        setSlot(slotData);
        setActiveCoupons(couponRes.data || []);
        setDependents(depRes.data || []);

        const provRes = await getProviderByIdApi(slotData.providerId);
        setProvider(provRes.data);
      } catch (err) {
        setError(err.response?.data?.message || 'Unable to load slot details');
      } finally {
        setLoading(false);
      }
    };
    loadDetails();
  }, [slotId]);

  const selectedService = (provider?.services || []).find((s) => String(s.id) === String(selectedServiceId));
  const baseFee = Number(selectedService ? selectedService.price : provider?.consultationFee ?? 500);
  const effectiveDuration = selectedService ? selectedService.durationMinutes : provider?.avgServiceMinutes;
  const finalFee = couponPreview ? Number(couponPreview.finalAmount) : baseFee;

  const handleApplyCoupon = async (codeOverride = promoCode) => {
    const clean = (codeOverride || '').trim();
    if (!clean) {
      setCouponPreview(null);
      setCouponError('');
      return;
    }
    setCouponError('');
    try {
      const res = await validateCouponApi(clean, baseFee);
      setCouponPreview(res.data);
      setPromoCode(res.data.code);
    } catch (err) {
      setCouponPreview(null);
      setCouponError(err.response?.data?.message || 'Invalid promo code');
    }
  };

  const handleFileChange = (e) => {
    const file = e.target.files?.[0];
    if (!file) {
      setAttachment({ name: '', contentType: '', dataUrl: '' });
      return;
    }
    if (file.size > 650 * 1024) {
      setError('Attachment file must be 650 KB or smaller.');
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      setAttachment({
        name: file.name,
        contentType: file.type || 'application/octet-stream',
        dataUrl: typeof reader.result === 'string' ? reader.result : '',
      });
    };
    reader.readAsDataURL(file);
  };

  const handleConfirm = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    setError('');
    try {
      if (isRecurring) {
        const res = await bookRecurringAppointmentsApi({
          timeSlotId: Number(slotId),
          recurrenceType,
          occurrences: Number(occurrences),
          reason,
          serviceOfferingId: selectedServiceId ? Number(selectedServiceId) : null,
          promoCode: couponPreview ? couponPreview.code : (promoCode.trim() || null),
          intakeNotes: intakeNotes.trim() || null,
          visitMode,
          dependentProfileId: selectedDependentId ? Number(selectedDependentId) : null,
        });
        setRecurringResult(res.data);
        setBookedAppt(res.data?.bookedAppointments?.[0] || null);
      } else {
        const res = await bookAppointmentApi({
          timeSlotId: Number(slotId),
          reason,
          serviceOfferingId: selectedServiceId ? Number(selectedServiceId) : null,
          promoCode: couponPreview ? couponPreview.code : (promoCode.trim() || null),
          intakeNotes: intakeNotes.trim() || null,
          attachmentName: attachment.name || null,
          attachmentContentType: attachment.contentType || null,
          attachmentDataUrl: attachment.dataUrl || null,
          visitMode,
          dependentProfileId: selectedDependentId ? Number(selectedDependentId) : null,
        });
        setBookedAppt(res.data);
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Could not complete booking');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <DashboardLayout
      title="Appointment Booking"
      subtitle="Review slot details and confirm your clash-free appointment"
      navItems={customerNavItems}
    >
      <div style={{ marginBottom: '16px' }}>
        <button
          type="button"
          className="back-link"
          style={{ background: 'none', border: 'none', cursor: 'pointer' }}
          onClick={() => navigate(-1)}
        >
          <ArrowLeft size={16} />
          Back to Available Slots
        </button>
      </div>

      {loading ? (
        <div className="card">
          <p className="text-muted">Loading booking summary...</p>
        </div>
      ) : bookedAppt ? (
        <div className="card confirmation-card">
          <span className="badge badge-success">
            <CheckCircle2 size={14} />
            {recurringResult ? `${recurringResult.bookedCount} Recurring Sessions Confirmed` : 'Appointment Confirmed'}
          </span>
          <h2 style={{ marginTop: '14px' }}>
            {recurringResult ? recurringResult.message : 'Your appointment has been successfully booked!'}
          </h2>
          <p className="text-muted" style={{ marginTop: '6px', marginBottom: '18px' }}>
            Keep your digital pass and QR code ready for instant check-in at the venue.
          </p>

          <DigitalPassCard appointment={bookedAppt} />

          {recurringResult?.bookedAppointments?.length > 1 && (
            <div className="card" style={{ marginTop: '16px', textAlign: 'left' }}>
              <h4 style={{ marginBottom: '8px' }}>All Series Sessions Created</h4>
              <div style={{ display: 'flex', flexDirection: 'column', gap: '6px', fontSize: '0.86rem' }}>
                {recurringResult.bookedAppointments.map((a) => (
                  <div key={a.id} style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap' }}>
                    <span><strong>{a.slotDate}</strong> ({a.startTime?.slice(0, 5)})</span>
                    <span className="ref-chip">{a.bookingReference} • {a.tokenCode}</span>
                  </div>
                ))}
              </div>
            </div>
          )}

          <div className="no-print" style={{ display: 'flex', gap: '12px', flexWrap: 'wrap', marginTop: '20px' }}>
            <Link to="/customer/appointments" className="btn btn-primary">
              <Ticket size={16} />
              View My Appointments
            </Link>
            <Link to="/customer/queue" className="btn btn-soft-primary">
              <Clock size={16} />
              Live Queue Tracking
            </Link>
            <Link to="/customer/providers" className="btn btn-outline">
              Browse More Providers
            </Link>
          </div>
        </div>
      ) : (
        <div className="booking-grid">
          <div className="card">
            <h3>Slot Summary</h3>
            {slot && provider && (
              <div className="summary-stack">
                <div className="summary-row">
                  <span className="stat-label">Provider</span>
                  <strong>{provider.fullName}</strong>
                </div>
                <div className="summary-row">
                  <span className="stat-label">Specialization</span>
                  <span>
                    {provider.specialization} ({provider.departmentOrCategory})
                  </span>
                </div>
                <div className="summary-row">
                  <span className="stat-label">Date</span>
                  <strong>{slot.slotDate}</strong>
                </div>
                <div className="summary-row">
                  <span className="stat-label">Time Window</span>
                  <strong>
                    {slot.startTime?.slice(0, 5)} – {slot.endTime?.slice(0, 5)}
                  </strong>
                </div>
                <div className="summary-row">
                  <span className="stat-label">Location / Branch</span>
                  <span className="meta-row">
                    <MapPin size={14} />{' '}
                    {provider.branchName
                      ? `${provider.branchName}${provider.branchCity ? ` (${provider.branchCity})` : ''}`
                      : provider.clinicOrLocation || 'Main Center'}
                  </span>
                </div>
                <div className="summary-row">
                  <span className="stat-label">Service &amp; Fee</span>
                  <strong>
                    {selectedService ? `${selectedService.name} — ` : ''}
                    INR {finalFee.toFixed(2)}
                    {couponPreview && (
                      <span className="text-success" style={{ marginLeft: '6px', fontSize: '0.82rem' }}>
                        (Saved INR {couponPreview.discountAmount})
                      </span>
                    )}
                  </strong>
                </div>
                <div className="summary-row">
                  <span className="stat-label">Avg. Service Time</span>
                  <span className="meta-row">
                    <Clock size={14} /> {effectiveDuration} mins
                  </span>
                </div>
                <div className="summary-row">
                  <span className="stat-label">Remaining Seats</span>
                  <span>
                    {slot.remainingCapacity} of {slot.maxCapacity} <StatusBadge status={slot.status} />
                  </span>
                </div>
              </div>
            )}
          </div>

          <div className="card">
            <h3>Confirm Details</h3>
            <p className="text-muted" style={{ marginTop: '4px', marginBottom: '16px' }}>
              Row-level slot locking ensures no double-booking or schedule overlap.
            </p>

            {error && (
              <div className="alert alert-danger">
                <AlertCircle size={16} />
                <span>{error}</span>
              </div>
            )}

            <form onSubmit={handleConfirm} className="form-stack">
              <div className="form-group">
                <label>
                  <Video size={14} style={{ verticalAlign: 'middle', marginRight: '4px' }} />
                  Appointment Mode
                </label>
                <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '10px' }}>
                  <button
                    type="button"
                    className={`btn ${visitMode === 'IN_PERSON' ? 'btn-primary' : 'btn-outline'}`}
                    onClick={() => setVisitMode('IN_PERSON')}
                  >
                    <Building2 size={15} /> In-Person Visit
                  </button>
                  <button
                    type="button"
                    className={`btn ${visitMode === 'VIRTUAL' ? 'btn-primary' : 'btn-outline'}`}
                    onClick={() => setVisitMode('VIRTUAL')}
                  >
                    <Video size={15} /> Video Consultation
                  </button>
                </div>
                {visitMode === 'VIRTUAL' && (
                  <small className="text-success">
                    A secure video consultation room link will be generated on your pass automatically.
                  </small>
                )}
              </div>

              <div className="form-group">
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                  <label>
                    <Users size={14} style={{ verticalAlign: 'middle', marginRight: '4px' }} />
                    Who is this visit for?
                  </label>
                  <Link to="/profile" style={{ fontSize: '0.78rem', color: 'var(--brand-primary)' }}>
                    Manage Family Members
                  </Link>
                </div>
                <select
                  value={selectedDependentId}
                  onChange={(e) => setSelectedDependentId(e.target.value)}
                >
                  <option value="">Myself (Primary Account Holder)</option>
                  {dependents.map((d) => (
                    <option key={d.id} value={d.id}>
                      {d.fullName} ({d.relationship}{d.age != null ? `, Age ${d.age}` : ''})
                    </option>
                  ))}
                </select>
              </div>

              {provider?.services?.length > 0 && (
                <div className="form-group">
                  <label>Select Service Type (Custom Duration &amp; Price)</label>
                  <select
                    value={selectedServiceId}
                    onChange={(e) => {
                      setSelectedServiceId(e.target.value);
                      setCouponPreview(null);
                    }}
                  >
                    <option value="">
                      Standard Consultation — {provider.avgServiceMinutes} min (INR {provider.consultationFee ?? 500})
                    </option>
                    {provider.services.map((svc) => (
                      <option key={svc.id} value={svc.id}>
                        {svc.name} — {svc.durationMinutes} min (INR {svc.price})
                      </option>
                    ))}
                  </select>
                </div>
              )}

              <div className="form-group">
                <label>
                  <Tag size={14} style={{ verticalAlign: 'middle', marginRight: '4px' }} />
                  Promo Code (Optional)
                </label>
                <div style={{ display: 'flex', gap: '8px' }}>
                  <input
                    type="text"
                    value={promoCode}
                    onChange={(e) => setPromoCode(e.target.value.toUpperCase())}
                    placeholder="Enter coupon code"
                  />
                  <button
                    type="button"
                    className="btn btn-outline btn-sm"
                    onClick={() => handleApplyCoupon()}
                  >
                    Apply
                  </button>
                </div>
                {couponError && <small style={{ color: 'var(--danger)' }}>{couponError}</small>}
                {couponPreview && (
                  <small className="text-success">
                    Applied {couponPreview.code}: {couponPreview.discountPercent}% off (-INR {couponPreview.discountAmount})
                  </small>
                )}
                {activeCoupons.length > 0 && (
                  <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap', marginTop: '6px' }}>
                    {activeCoupons.slice(0, 4).map((c) => (
                      <button
                        key={c.id}
                        type="button"
                        className="pill-btn"
                        style={{ fontSize: '0.74rem', padding: '2px 8px' }}
                        onClick={() => handleApplyCoupon(c.code)}
                      >
                        {c.code} ({c.discountPercent}% OFF)
                      </button>
                    ))}
                  </div>
                )}
              </div>

              <div className="form-group">
                <label>Reason for Visit / Short Title (Optional)</label>
                <input
                  type="text"
                  maxLength={255}
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                  placeholder="e.g. Regular Checkup, Follow-up Consultation"
                />
              </div>

              <div className="form-group">
                <label>Pre-Visit Intake Notes / Symptoms (Optional)</label>
                <textarea
                  rows="3"
                  maxLength={2000}
                  value={intakeNotes}
                  onChange={(e) => setIntakeNotes(e.target.value)}
                  placeholder="Share symptoms, allergies, or questions ahead of your visit..."
                />
              </div>

              {!isRecurring && (
                <div className="form-group">
                  <label>
                    <Upload size={14} style={{ verticalAlign: 'middle', marginRight: '4px' }} />
                    Attach Pre-Visit Report / Document (Optional, Max 650KB)
                  </label>
                  <input type="file" accept=".pdf,image/*" onChange={handleFileChange} />
                  {attachment.name && (
                    <small className="text-success">Attached: {attachment.name}</small>
                  )}
                </div>
              )}

              <div
                style={{
                  padding: '12px',
                  borderRadius: '10px',
                  border: '1px solid var(--border-color)',
                  background: 'var(--bg-muted)',
                }}
              >
                <label className="checkbox-inline" style={{ fontWeight: 600 }}>
                  <input
                    type="checkbox"
                    checked={isRecurring}
                    onChange={(e) => setIsRecurring(e.target.checked)}
                  />
                  <span>
                    <Repeat size={14} style={{ verticalAlign: 'middle', marginRight: '4px' }} />
                    Book Recurring Series (Same slot across future weeks/months)
                  </span>
                </label>
                {isRecurring && (
                  <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '10px', marginTop: '10px' }}>
                    <select value={recurrenceType} onChange={(e) => setRecurrenceType(e.target.value)}>
                      <option value="WEEKLY">Weekly</option>
                      <option value="BIWEEKLY">Every 2 Weeks</option>
                      <option value="MONTHLY">Monthly</option>
                    </select>
                    <select value={occurrences} onChange={(e) => setOccurrences(Number(e.target.value))}>
                      {[2, 3, 4, 5, 6].map((n) => (
                        <option key={n} value={n}>
                          {n} Sessions
                        </option>
                      ))}
                    </select>
                  </div>
                )}
              </div>

              <button
                type="submit"
                className="btn btn-primary btn-lg btn-full"
                disabled={submitting || !slot || slot.status !== 'AVAILABLE'}
              >
                <CalendarCheck2 size={18} />
                {submitting
                  ? 'Confirming...'
                  : isRecurring
                  ? `Confirm Recurring Series (${occurrences} sessions)`
                  : 'Confirm Clash-Free Booking'}
              </button>
            </form>
          </div>
        </div>
      )}
    </DashboardLayout>
  );
}
