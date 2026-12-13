import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Calendar,
  Clock,
  MapPin,
  XCircle,
  CheckCircle2,
  AlertCircle,
  Search,
  CalendarPlus,
  Printer,
  RefreshCw,
  Star,
  UserCheck,
  QrCode,
  CreditCard,
  ExternalLink,
  Navigation,
  Mail,
  Video,
  Users,
} from 'lucide-react';
import DashboardLayout from '../../components/DashboardLayout';
import StatusBadge from '../../components/StatusBadge';
import EmptyState from '../../components/EmptyState';
import DigitalPassModal from '../../components/DigitalPassModal';
import ArrivalAssistantModal from '../../components/ArrivalAssistantModal';
import AvailabilityCalendar from '../../components/AvailabilityCalendar';
import { customerNavItems } from '../../components/navConfig';
import {
  cancelAppointmentApi,
  downloadAppointmentReceiptPdfApi,
  getLeaveAlternativesApi,
  getMyAppointmentsApi,
  rescheduleAppointmentApi,
  resendConfirmationEmailApi,
} from '../../api/appointmentApi';
import {
  createPaymentOrderApi,
  recordPaymentFailureApi,
  verifyPaymentApi,
} from '../../api/paymentApi';
import { downloadBackendIcsApi, getAppointmentCalendarLinksApi } from '../../api/calendarApi';
import { getProviderCalendarApi, getSlotsByProviderApi } from '../../api/slotApi';
import { selfCheckInApi } from '../../api/queueApi';
import { submitReviewApi } from '../../api/reviewApi';
import { downloadAppointmentIcs } from '../../utils/calendarExport';

const STATUS_FILTERS = ['', 'BOOKED', 'CHECKED_IN', 'WAITING', 'SERVING', 'COMPLETED', 'CANCELLED'];
const todayStr = () => new Date().toISOString().split('T')[0];

export default function MyAppointmentsPage() {
  const [appointments, setAppointments] = useState([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState(null);
  const [success, setSuccess] = useState('');
  const [error, setError] = useState('');

  // Reschedule modal state with Calendar
  const [rescheduleTarget, setRescheduleTarget] = useState(null);
  const [availableSlots, setAvailableSlots] = useState([]);
  const [resCalYear, setResCalYear] = useState(new Date().getFullYear());
  const [resCalMonth, setResCalMonth] = useState(new Date().getMonth() + 1);
  const [resCalDays, setResCalDays] = useState([]);
  const [resSelectedDate, setResSelectedDate] = useState('');
  const [selectedNewSlotId, setSelectedNewSlotId] = useState('');
  const [loadingSlots, setLoadingSlots] = useState(false);
  const [leaveAlternatives, setLeaveAlternatives] = useState(null);

  // Review modal state
  const [reviewTarget, setReviewTarget] = useState(null);
  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState('');

  // QR Pass & Arrival modal state
  const [qrTarget, setQrTarget] = useState(null);
  const [calendarLinksModal, setCalendarLinksModal] = useState(null);
  const [arrivalTarget, setArrivalTarget] = useState(null);

  const loadAppointments = async (status = statusFilter) => {
    setLoading(true);
    setError('');
    try {
      const res = await getMyAppointmentsApi(status || undefined);
      setAppointments(res.data || []);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load appointments');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAppointments('');
  }, []);

  const handleCancel = async (appt) => {
    if (!window.confirm(`Cancel booking ${appt.bookingReference} with ${appt.providerName}?`)) {
      return;
    }
    setBusyId(appt.id);
    setSuccess('');
    setError('');
    try {
      await cancelAppointmentApi(appt.id);
      setSuccess(`Booking ${appt.bookingReference} cancelled and slot seat released.`);
      await loadAppointments();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to cancel appointment');
    } finally {
      setBusyId(null);
    }
  };

  const handleSelfCheckIn = async (appt) => {
    setBusyId(appt.id);
    setSuccess('');
    setError('');
    try {
      await selfCheckInApi(appt.id);
      setSuccess(`Checked in for ${appt.bookingReference}! Track your queue position live.`);
      await loadAppointments();
    } catch (err) {
      setError(err.response?.data?.message || 'Check-in failed');
    } finally {
      setBusyId(null);
    }
  };

  const openReschedule = async (appt) => {
    const now = new Date();
    const y = now.getFullYear();
    const m = now.getMonth() + 1;
    setRescheduleTarget(appt);
    setResCalYear(y);
    setResCalMonth(m);
    setResSelectedDate('');
    setSelectedNewSlotId('');
    setLeaveAlternatives(null);
    setLoadingSlots(true);
    setError('');
    try {
      const [calRes, slotRes, altRes] = await Promise.all([
        getProviderCalendarApi(appt.providerId, y, m),
        getSlotsByProviderApi(appt.providerId),
        getLeaveAlternativesApi(appt.id).catch(() => ({ data: null })),
      ]);
      setResCalDays(calRes.data?.days || []);
      const open = (slotRes.data || []).filter(
        (s) => s.status === 'AVAILABLE' && s.id !== appt.timeSlotId
      );
      setAvailableSlots(open);
      setLeaveAlternatives(altRes.data || null);
    } catch (err) {
      setError(err.response?.data?.message || 'Could not load alternative slots');
      setRescheduleTarget(null);
    } finally {
      setLoadingSlots(false);
    }
  };

  const handleRescheduleMonthChange = async (y, m) => {
    if (!rescheduleTarget) return;
    setResCalYear(y);
    setResCalMonth(m);
    try {
      const calRes = await getProviderCalendarApi(rescheduleTarget.providerId, y, m);
      setResCalDays(calRes.data?.days || []);
    } catch {
      setResCalDays([]);
    }
  };

  const handleRescheduleSelectDay = async (day) => {
    if (!rescheduleTarget) return;
    setResSelectedDate(day.date);
    setSelectedNewSlotId('');
    setLoadingSlots(true);
    try {
      const res = await getSlotsByProviderApi(rescheduleTarget.providerId, day.date);
      const open = (res.data || []).filter(
        (s) => s.status === 'AVAILABLE' && s.id !== rescheduleTarget.timeSlotId
      );
      setAvailableSlots(open);
    } catch {
      setAvailableSlots([]);
    } finally {
      setLoadingSlots(false);
    }
  };

  const handleConfirmReschedule = async (e) => {
    e.preventDefault();
    if (!selectedNewSlotId) return;
    setBusyId(rescheduleTarget.id);
    setSuccess('');
    setError('');
    try {
      await rescheduleAppointmentApi(rescheduleTarget.id, Number(selectedNewSlotId));
      setSuccess(`Appointment ${rescheduleTarget.bookingReference} rescheduled!`);
      setRescheduleTarget(null);
      await loadAppointments();
    } catch (err) {
      setError(err.response?.data?.message || 'Reschedule failed');
    } finally {
      setBusyId(null);
    }
  };

  const handleSubmitReview = async (e) => {
    e.preventDefault();
    setBusyId(reviewTarget.id);
    setSuccess('');
    setError('');
    try {
      await submitReviewApi({
        appointmentId: reviewTarget.id,
        rating,
        comment,
      });
      setSuccess(`Thank you for rating ${reviewTarget.providerName}!`);
      setReviewTarget(null);
      setComment('');
      setRating(5);
      await loadAppointments();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to submit review');
    } finally {
      setBusyId(null);
    }
  };

  const loadRazorpayCheckoutScript = () =>
    new Promise((resolve) => {
      if (window.Razorpay) {
        resolve(true);
        return;
      }
      const script = document.createElement('script');
      script.src = 'https://checkout.razorpay.com/v1/checkout.js';
      script.onload = () => resolve(true);
      script.onerror = () => resolve(false);
      document.body.appendChild(script);
    });

  const handlePayNow = async (appt) => {
    setBusyId(appt.id);
    setSuccess('');
    setError('');
    try {
      const res = await createPaymentOrderApi(appt.id);
      const order = res.data;
      if (!order.razorpayConfigured) {
        setError(
          order.notice ||
            'Razorpay test credentials (RAZORPAY_KEY_ID, RAZORPAY_KEY_SECRET) are not configured on the backend.'
        );
        return;
      }

      const loaded = await loadRazorpayCheckoutScript();
      if (!loaded || !window.Razorpay) {
        setError('Could not load Razorpay Checkout script. Check your internet connection.');
        return;
      }

      const rzp = new window.Razorpay({
        key: order.keyId,
        amount: order.amountInPaise,
        currency: order.currency || 'INR',
        name: 'QueueFlow',
        description: `Consultation (${appt.bookingReference}) - ${appt.providerName}`,
        order_id: order.razorpayOrderId,
        handler: async (response) => {
          try {
            await verifyPaymentApi({
              appointmentId: appt.id,
              razorpayOrderId: response.razorpay_order_id,
              razorpayPaymentId: response.razorpay_payment_id,
              razorpaySignature: response.razorpay_signature,
            });
            setSuccess(`Payment verified for ${appt.bookingReference}! Receipt updated.`);
            await loadAppointments();
          } catch (vErr) {
            setError(vErr.response?.data?.message || 'Payment verification failed');
          }
        },
        prefill: {
          name: appt.customerName,
          email: appt.customerEmail,
        },
        theme: { color: '#0a76d8' },
      });

      rzp.on('payment.failed', async (failResp) => {
        try {
          await recordPaymentFailureApi(
            order.razorpayOrderId,
            failResp?.error?.description || 'Payment failed at Razorpay gateway'
          );
          await loadAppointments();
        } catch {
          // ignore
        }
        setError(failResp?.error?.description || 'Payment failed at gateway');
      });

      rzp.open();
    } catch (err) {
      setError(err.response?.data?.message || 'Could not initiate payment order');
    } finally {
      setBusyId(null);
    }
  };

  const handleOpenCalendarSync = async (appt) => {
    setError('');
    try {
      const res = await getAppointmentCalendarLinksApi(appt.id);
      setCalendarLinksModal({ appt, links: res.data });
    } catch (err) {
      setError(err.response?.data?.message || 'Could not generate calendar sync links');
    }
  };

  const handleResendTicketEmail = async (appt) => {
    setBusyId(appt.id);
    setSuccess('');
    setError('');
    try {
      const res = await resendConfirmationEmailApi(appt.id);
      if (res.data) {
        setSuccess(res.message || `Ticket confirmation emailed to ${appt.customerEmail}`);
      } else {
        setError(res.message || 'Email gateway is not configured on the backend.');
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to resend ticket confirmation email');
    } finally {
      setBusyId(null);
    }
  };

  return (
    <DashboardLayout
      title="My Appointments"
      subtitle="Check in, reschedule, download calendar invites, print token passes, and rate visits"
      navItems={customerNavItems}
    >
      <div className="filter-pills no-print">
        {STATUS_FILTERS.map((st) => (
          <button
            key={st || 'ALL'}
            type="button"
            className={`pill-btn ${statusFilter === st ? 'pill-btn-active' : ''}`}
            onClick={() => {
              setStatusFilter(st);
              loadAppointments(st);
            }}
          >
            {st ? st.replace('_', ' ') : 'All'}
          </button>
        ))}
      </div>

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

      {loading ? (
        <div className="card" style={{ marginTop: '20px' }}>
          <p className="text-muted">Loading appointments...</p>
        </div>
      ) : appointments.length === 0 ? (
        <div style={{ marginTop: '20px' }}>
          <EmptyState
            icon={Calendar}
            title="No appointments found"
            description="Book a time slot with any service provider to see your booking history here."
            action={
              <Link to="/customer/providers" className="btn btn-primary">
                <Search size={16} />
                Browse Providers
              </Link>
            }
          />
        </div>
      ) : (
        <div className="appt-list" style={{ marginTop: '20px' }}>
          {appointments.map((appt) => {
            const canCancel =
              appt.status === 'BOOKED' || appt.status === 'CHECKED_IN' || appt.status === 'WAITING';
            const canCheckInToday = appt.status === 'BOOKED' && appt.slotDate === todayStr();
            const canReschedule = appt.status === 'BOOKED';
            const canReview = appt.status === 'COMPLETED' && !appt.hasReviewed;

            return (
              <div key={appt.id} className="card appt-card">
                <div className="appt-card-top">
                  <div>
                    <div className="appt-ref-row">
                      <span className="ref-chip">{appt.bookingReference}</span>
                      <span className="token-chip">
                        Token {appt.tokenCode || `A${String(appt.tokenNumber).padStart(3, '0')}`}
                      </span>
                      {appt.visitMode === 'VIRTUAL' && (
                        <span className="badge badge-info">
                          <Video size={12} /> Video Visit
                        </span>
                      )}
                      {appt.patientName && (
                        <span className="badge badge-brand">
                          <Users size={12} /> For: {appt.patientName}
                          {appt.patientRelationship ? ` (${appt.patientRelationship})` : ''}
                        </span>
                      )}
                    </div>
                    <h3 style={{ marginTop: '10px' }}>{appt.providerName}</h3>
                    <p className="provider-spec">{appt.specialization}</p>
                  </div>
                  <StatusBadge status={appt.status} />
                </div>

                <div className="appt-meta-row">
                  <span className="meta-row">
                    <Calendar size={15} /> {appt.slotDate}
                  </span>
                  <span className="meta-row">
                    <Clock size={15} /> {appt.startTime?.slice(0, 5)} – {appt.endTime?.slice(0, 5)}
                  </span>
                  <span className="meta-row">
                    <MapPin size={15} />{' '}
                    {appt.branchName || appt.clinicOrLocation || 'Main Center'}
                  </span>
                  <span className="meta-row">
                    <CreditCard size={15} /> INR {appt.quotedFee ?? appt.consultationFee ?? 500}
                    {appt.promoCode && (
                      <span className="text-success" style={{ fontSize: '0.78rem' }}>
                        ({appt.promoCode}: -INR {appt.discountAmount})
                      </span>
                    )}{' '}
                    • Payment: <StatusBadge status={appt.paymentStatus || 'UNPAID'} />
                  </span>
                </div>

                {appt.serviceName && (
                  <p className="text-muted" style={{ marginTop: '8px' }}>
                    <strong>Service:</strong> {appt.serviceName}{' '}
                    {appt.serviceDurationMinutes ? `(${appt.serviceDurationMinutes} mins)` : ''}
                  </p>
                )}

                {appt.reason && (
                  <p className="text-muted" style={{ marginTop: '6px' }}>
                    <strong>Notes:</strong> {appt.reason}
                  </p>
                )}

                {appt.intakeNotes && (
                  <p className="text-muted" style={{ marginTop: '6px' }}>
                    <strong>Pre-Visit Intake:</strong> {appt.intakeNotes}
                    {appt.attachmentDataUrl && (
                      <>
                        {' '}
                        •{' '}
                        <a
                          href={appt.attachmentDataUrl}
                          download={appt.attachmentName || 'report'}
                          style={{ color: 'var(--brand-primary)', textDecoration: 'underline' }}
                        >
                          Download {appt.attachmentName || 'Attachment'}
                        </a>
                      </>
                    )}
                  </p>
                )}

                {appt.completionNotes && (
                  <div className="alert alert-success" style={{ marginTop: '10px', justifyContent: 'space-between', flexWrap: 'wrap', gap: '8px' }}>
                    <span>
                      <strong>Visit Summary:</strong> {appt.completionNotes}
                      {appt.followUpSuggestedDays
                        ? ` (Recommended follow-up in ${appt.followUpSuggestedDays} days)`
                        : ''}
                    </span>
                    <Link
                      to={`/customer/providers/${appt.providerId}/slots`}
                      className="btn btn-outline btn-sm"
                    >
                      Book Follow-Up
                    </Link>
                  </div>
                )}

                {appt.refundNote && (
                  <div className="alert alert-info" style={{ marginTop: '10px' }}>
                    <span>
                      <strong>Refund Calculation:</strong> {appt.refundNote}
                    </span>
                  </div>
                )}

                <div className="appt-actions no-print" style={{ gap: '8px', flexWrap: 'wrap' }}>
                  {appt.visitMode === 'VIRTUAL' &&
                    appt.meetingUrl &&
                    appt.status !== 'CANCELLED' &&
                    appt.status !== 'COMPLETED' && (
                      <a
                        href={appt.meetingUrl}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="btn btn-success btn-sm"
                      >
                        <Video size={15} /> Join Video Call <ExternalLink size={12} />
                      </a>
                    )}
                  {canCheckInToday && (
                    <button
                      type="button"
                      className="btn btn-primary btn-sm"
                      disabled={busyId === appt.id}
                      onClick={() => handleSelfCheckIn(appt)}
                    >
                      <UserCheck size={15} /> Check In Now
                    </button>
                  )}
                  {canCancel && (
                    <Link to="/customer/queue" className="btn btn-outline btn-sm">
                      <Clock size={15} /> Track Queue
                    </Link>
                  )}
                  {canReschedule && (
                    <button
                      type="button"
                      className="btn btn-outline btn-sm"
                      onClick={() => openReschedule(appt)}
                    >
                      <RefreshCw size={15} /> Reschedule
                    </button>
                  )}
                  {appt.status !== 'CANCELLED' && (
                    <>
                      <button
                        type="button"
                        className="btn btn-outline btn-sm"
                        onClick={() => setQrTarget(appt)}
                      >
                        <QrCode size={15} /> QR Pass
                      </button>
                      <button
                        type="button"
                        className="btn btn-soft-primary btn-sm"
                        onClick={() =>
                          downloadAppointmentReceiptPdfApi(appt.id, appt.bookingReference)
                        }
                      >
                        <Printer size={15} /> PDF Receipt
                      </button>
                      <button
                        type="button"
                        className="btn btn-outline btn-sm"
                        onClick={() => handleOpenCalendarSync(appt)}
                      >
                        <CalendarPlus size={15} /> Calendar Sync
                      </button>
                      {(appt.paymentStatus === 'UNPAID' ||
                        appt.paymentStatus === 'PENDING' ||
                        appt.paymentStatus === 'FAILED' ||
                        !appt.paymentStatus) && (
                        <button
                          type="button"
                          className="btn btn-primary btn-sm"
                          disabled={busyId === appt.id}
                          onClick={() => handlePayNow(appt)}
                        >
                          <CreditCard size={15} /> Pay INR {appt.quotedFee ?? appt.consultationFee ?? 500}
                        </button>
                      )}
                      <button
                        type="button"
                        className="btn btn-outline btn-sm"
                        onClick={() => downloadAppointmentIcs(appt)}
                      >
                        <CalendarPlus size={15} /> .ics
                      </button>
                      <button
                        type="button"
                        className="btn btn-outline btn-sm"
                        disabled={busyId === appt.id}
                        onClick={() => handleResendTicketEmail(appt)}
                      >
                        <Mail size={15} /> Email Ticket
                      </button>
                      <button
                        type="button"
                        className="btn btn-outline btn-sm"
                        onClick={() => setArrivalTarget(appt)}
                      >
                        <Navigation size={15} /> Travel & Arrival
                      </button>
                      <button
                        type="button"
                        className="btn btn-outline btn-sm"
                        onClick={() => window.print()}
                      >
                        <Printer size={15} /> Print Pass
                      </button>
                    </>
                  )}
                  {canReview && (
                    <button
                      type="button"
                      className="btn btn-primary btn-sm"
                      onClick={() => {
                        setReviewTarget(appt);
                        setRating(5);
                        setComment('');
                      }}
                    >
                      <Star size={15} /> Rate Visit
                    </button>
                  )}
                  {(appt.status === 'COMPLETED' || appt.status === 'CANCELLED') && (
                    <Link
                      to={`/customer/providers/${appt.providerId}/slots`}
                      className="btn btn-soft-primary btn-sm"
                    >
                      <RefreshCw size={15} /> Quick Rebook
                    </Link>
                  )}
                  {appt.hasReviewed && (
                    <span className="rating-pill">
                      <Star size={12} /> Reviewed
                    </span>
                  )}
                  {canCancel && (
                    <button
                      type="button"
                      className="btn btn-danger-outline btn-sm"
                      disabled={busyId === appt.id}
                      onClick={() => handleCancel(appt)}
                    >
                      <XCircle size={15} />
                      {busyId === appt.id ? 'Cancelling...' : 'Cancel'}
                    </button>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      )}

      {/* Reschedule Modal with Interactive Calendar */}
      {rescheduleTarget && (
        <div className="modal-backdrop">
          <div className="modal-card" style={{ maxWidth: '680px' }}>
            <h3 className="edoc-panel-title">Reschedule {rescheduleTarget.bookingReference}</h3>
            <p className="text-muted" style={{ marginTop: '4px', marginBottom: '14px' }}>
              Select a date on {rescheduleTarget.providerName}&apos;s calendar and pick a new slot. Your
              previous slot is released only after confirmation.
            </p>

            {leaveAlternatives?.affectedByLeave && (
              <div className="alert alert-danger" style={{ marginBottom: '12px', alignItems: 'flex-start' }}>
                <AlertCircle size={16} style={{ flexShrink: 0, marginTop: '2px' }} />
                <div>
                  <strong>Provider Unavailability Notice:</strong>{' '}
                  {leaveAlternatives.leaveReason ||
                    `${rescheduleTarget.providerName} is unavailable for this slot.`}
                  <div style={{ fontSize: '0.82rem', marginTop: '4px' }}>
                    Choose a new date below or book directly with an alternative provider in the same specialty.
                  </div>
                </div>
              </div>
            )}

            {leaveAlternatives?.alternativeProviders?.length > 0 && (
              <div
                style={{
                  background: 'var(--bg-muted)',
                  border: '1px solid var(--border-color)',
                  borderRadius: '10px',
                  padding: '10px 12px',
                  marginBottom: '14px',
                }}
              >
                <div style={{ fontSize: '0.82rem', fontWeight: 700, marginBottom: '8px' }}>
                  Alternative Providers Available:
                </div>
                <div style={{ display: 'flex', flexWrap: 'wrap', gap: '8px' }}>
                  {leaveAlternatives.alternativeProviders.map((prov) => (
                    <Link
                      key={prov.id}
                      to={`/customer/providers/${prov.id}/slots`}
                      className="btn btn-soft-primary btn-sm"
                    >
                      {prov.fullName} ({prov.specialization || prov.serviceCategory})
                    </Link>
                  ))}
                </div>
              </div>
            )}

            <AvailabilityCalendar
              year={resCalYear}
              month={resCalMonth}
              days={resCalDays}
              selectedDate={resSelectedDate}
              onSelectDate={handleRescheduleSelectDay}
              onMonthChange={handleRescheduleMonthChange}
            />

            <div style={{ marginTop: '14px' }}>
              {loadingSlots ? (
                <p className="text-muted">Loading available slots...</p>
              ) : availableSlots.length === 0 ? (
                <p className="text-muted">
                  No alternative open slots found
                  {resSelectedDate ? ` for ${resSelectedDate}` : ''}. Try picking another green date.
                </p>
              ) : (
                <form onSubmit={handleConfirmReschedule} className="form-stack">
                  <div className="form-group">
                    <label>
                      Choose New Time Slot {resSelectedDate ? `(${resSelectedDate})` : '(All Open)'}
                    </label>
                    <select
                      value={selectedNewSlotId}
                      onChange={(e) => setSelectedNewSlotId(e.target.value)}
                      required
                    >
                      <option value="">-- Select an open slot --</option>
                      {availableSlots.map((s) => (
                        <option key={s.id} value={s.id}>
                          {s.slotDate} • {s.startTime.slice(0, 5)} – {s.endTime.slice(0, 5)} (
                          {s.remainingCapacity} open)
                        </option>
                      ))}
                    </select>
                  </div>

                  <div style={{ display: 'flex', gap: '10px', justifyContent: 'flex-end' }}>
                    <button
                      type="button"
                      className="btn btn-outline"
                      onClick={() => setRescheduleTarget(null)}
                    >
                      Close
                    </button>
                    <button type="submit" className="btn btn-primary" disabled={!selectedNewSlotId}>
                      Confirm Reschedule
                    </button>
                  </div>
                </form>
              )}

              {availableSlots.length === 0 && !loadingSlots && (
                <div style={{ marginTop: '16px', textAlign: 'right' }}>
                  <button
                    type="button"
                    className="btn btn-outline"
                    onClick={() => setRescheduleTarget(null)}
                  >
                    Close
                  </button>
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Review Modal */}
      {reviewTarget && (
        <div className="modal-backdrop">
          <div className="modal-card">
            <h3 className="edoc-panel-title">Rate Your Visit with {reviewTarget.providerName}</h3>
            <p className="text-muted" style={{ marginTop: '4px', marginBottom: '16px' }}>
              Ref: {reviewTarget.bookingReference}
            </p>

            <form onSubmit={handleSubmitReview} className="form-stack">
              <div className="form-group">
                <label>Rating</label>
                <div className="star-picker">
                  {[1, 2, 3, 4, 5].map((num) => (
                    <button
                      key={num}
                      type="button"
                      className={`star-btn ${rating >= num ? 'star-btn-active' : ''}`}
                      onClick={() => setRating(num)}
                    >
                      <Star size={15} /> {num}
                    </button>
                  ))}
                </div>
              </div>

              <div className="form-group">
                <label>Feedback (Optional)</label>
                <textarea
                  rows="3"
                  maxLength={500}
                  value={comment}
                  onChange={(e) => setComment(e.target.value)}
                  placeholder="Share your experience with this provider..."
                />
              </div>

              <div style={{ display: 'flex', gap: '10px', justifyContent: 'flex-end' }}>
                <button
                  type="button"
                  className="btn btn-outline"
                  onClick={() => setReviewTarget(null)}
                >
                  Cancel
                </button>
                <button type="submit" className="btn btn-primary">
                  Submit Review
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
      {/* QR Digital Token Pass Modal */}
      <DigitalPassModal
        appointment={qrTarget}
        onClose={() => setQrTarget(null)}
      />

      {/* Google / Outlook Calendar Sync Modal */}
      {calendarLinksModal && (
        <div className="modal-backdrop">
          <div className="modal-card" style={{ maxWidth: '520px' }}>
            <h3 className="edoc-panel-title">
              Sync Appointment to External Calendar
            </h3>
            <p className="text-muted" style={{ fontSize: '0.84rem', marginTop: '4px', marginBottom: '14px' }}>
              Add <strong>{calendarLinksModal.appt.bookingReference}</strong> with{' '}
              {calendarLinksModal.appt.providerName} to your preferred calendar app.
            </p>

            <div style={{ display: 'flex', flexDirection: 'column', gap: '10px' }}>
              <a
                href={calendarLinksModal.links.googleCalendarUrl}
                target="_blank"
                rel="noreferrer"
                className="btn btn-primary"
              >
                <ExternalLink size={15} /> Add to Google Calendar
              </a>
              <a
                href={calendarLinksModal.links.outlookWebUrl}
                target="_blank"
                rel="noreferrer"
                className="btn btn-soft-primary"
              >
                <ExternalLink size={15} /> Add to Outlook.com Calendar
              </a>
              <a
                href={calendarLinksModal.links.office365Url}
                target="_blank"
                rel="noreferrer"
                className="btn btn-outline"
              >
                <ExternalLink size={15} /> Add to Office 365 Calendar
              </a>
              <button
                type="button"
                className="btn btn-outline"
                onClick={() =>
                  downloadBackendIcsApi(
                    calendarLinksModal.appt.id,
                    calendarLinksModal.appt.bookingReference
                  )
                }
              >
                <CalendarPlus size={15} /> Download Sync .ics (Updated / Cancel-Aware)
              </button>
            </div>

            {calendarLinksModal.links.syncNote && (
              <p className="text-muted" style={{ fontSize: '0.78rem', marginTop: '12px' }}>
                {calendarLinksModal.links.syncNote}
              </p>
            )}

            <div style={{ display: 'flex', justifyContent: 'flex-end', marginTop: '16px' }}>
              <button
                type="button"
                className="btn btn-outline btn-sm"
                onClick={() => setCalendarLinksModal(null)}
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}

      {arrivalTarget && (
        <ArrivalAssistantModal
          appointment={arrivalTarget}
          onClose={() => setArrivalTarget(null)}
        />
      )}
    </DashboardLayout>
  );
}
