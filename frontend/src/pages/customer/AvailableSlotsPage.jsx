import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  Calendar,
  Clock,
  MapPin,
  CheckCircle2,
  AlertCircle,
  Star,
  Sparkles,
} from 'lucide-react';
import DashboardLayout from '../../components/DashboardLayout';
import StatusBadge from '../../components/StatusBadge';
import EmptyState from '../../components/EmptyState';
import AvailabilityCalendar from '../../components/AvailabilityCalendar';
import UserAvatar from '../../components/UserAvatar';
import { customerNavItems } from '../../components/navConfig';
import { getProviderByIdApi } from '../../api/providerApi';
import { getProviderCalendarApi, getSlotsByProviderApi } from '../../api/slotApi';
import { joinWaitlistApi } from '../../api/waitlistApi';
import { getProviderReviewsApi } from '../../api/reviewApi';
import { getProviderCrowdInsightsApi } from '../../api/intelligenceApi';

const todayStr = () => new Date().toISOString().split('T')[0];

export default function AvailableSlotsPage() {
  const { providerId } = useParams();
  const navigate = useNavigate();
  const now = new Date();

  const [provider, setProvider] = useState(null);
  const [calendarYear, setCalendarYear] = useState(now.getFullYear());
  const [calendarMonth, setCalendarMonth] = useState(now.getMonth() + 1);
  const [calendarDays, setCalendarDays] = useState([]);
  const [calendarLoading, setCalendarLoading] = useState(true);

  const [slots, setSlots] = useState([]);
  const [reviews, setReviews] = useState([]);
  const [crowdInsight, setCrowdInsight] = useState(null);
  const [selectedDate, setSelectedDate] = useState(todayStr());
  const [selectedDayMeta, setSelectedDayMeta] = useState(null);
  const [waitlistDate, setWaitlistDate] = useState(todayStr());
  const [loading, setLoading] = useState(true);
  const [joiningId, setJoiningId] = useState(null);
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');

  const loadCalendarMonth = async (y = calendarYear, m = calendarMonth) => {
    setCalendarLoading(true);
    try {
      const res = await getProviderCalendarApi(providerId, y, m);
      const days = res.data?.days || [];
      setCalendarDays(days);
      const currentSelected = days.find((d) => d.date === selectedDate);
      if (currentSelected) {
        setSelectedDayMeta(currentSelected);
      } else {
        const firstOpen = days.find((d) => d.dayState === 'AVAILABLE' || d.dayState === 'LIMITED');
        if (firstOpen) {
          setSelectedDate(firstOpen.date);
          setWaitlistDate(firstOpen.date);
          setSelectedDayMeta(firstOpen);
        }
      }
    } catch {
      setCalendarDays([]);
    } finally {
      setCalendarLoading(false);
    }
  };

  const loadSlots = async (dateFilter = selectedDate) => {
    setLoading(true);
    setError('');
    try {
      const [provRes, slotRes, revRes, crowdRes] = await Promise.all([
        getProviderByIdApi(providerId),
        getSlotsByProviderApi(providerId, dateFilter || undefined),
        getProviderReviewsApi(providerId).catch(() => ({ data: [] })),
        getProviderCrowdInsightsApi({ date: dateFilter || todayStr() }).catch(() => ({ data: [] })),
      ]);
      setProvider(provRes.data);
      setSlots(slotRes.data || []);
      setReviews(revRes.data || []);
      const foundCrowd = (crowdRes.data || []).find((c) => String(c.providerId) === String(providerId));
      setCrowdInsight(foundCrowd || null);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load slots');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadCalendarMonth(calendarYear, calendarMonth);
    loadSlots(selectedDate);
  }, [providerId]);

  const handleMonthChange = (newYear, newMonth) => {
    setCalendarYear(newYear);
    setCalendarMonth(newMonth);
    loadCalendarMonth(newYear, newMonth);
  };

  const handleSelectCalendarDay = (day) => {
    setSelectedDate(day.date);
    setWaitlistDate(day.date);
    setSelectedDayMeta(day);
    loadSlots(day.date);
  };

  const handleJoinSlotWaitlist = async (slot) => {
    setJoiningId(slot.id);
    setNotice('');
    setError('');
    try {
      await joinWaitlistApi({
        providerId: Number(providerId),
        timeSlotId: slot.id,
        desiredDate: slot.slotDate,
      });
      setNotice(
        `Added to Smart Waiting List for ${slot.slotDate} (${slot.startTime.slice(0, 5)}). You will be notified if someone cancels!`
      );
    } catch (err) {
      setError(err.response?.data?.message || 'Could not join waiting list');
    } finally {
      setJoiningId(null);
    }
  };

  const handleJoinDateWaitlist = async () => {
    setJoiningId('date');
    setNotice('');
    setError('');
    try {
      await joinWaitlistApi({
        providerId: Number(providerId),
        timeSlotId: null,
        desiredDate: waitlistDate,
      });
      setNotice(
        `Added to Smart Waiting List for ${waitlistDate}. We will notify you if any slot opens up!`
      );
    } catch (err) {
      setError(err.response?.data?.message || 'Could not join waiting list');
    } finally {
      setJoiningId(null);
    }
  };

  const openSlotsCount = slots.filter((s) => s.status === 'AVAILABLE').length;

  return (
    <DashboardLayout
      title={provider ? `Book Slot — ${provider.fullName}` : 'Available Time Slots'}
      subtitle={provider ? `${provider.specialization} • ${provider.departmentOrCategory}` : ''}
      navItems={customerNavItems}
    >
      <div style={{ marginBottom: '16px' }}>
        <Link to="/customer/providers" className="back-link">
          <ArrowLeft size={16} />
          Back to Providers
        </Link>
      </div>

      {provider && (
        <div className="card provider-banner">
          <div style={{ display: 'flex', gap: '16px', alignItems: 'flex-start' }}>
            <UserAvatar src={provider.profileImageUrl} name={provider.fullName} size={62} />
            <div>
              <h2>{provider.fullName}</h2>
              <p className="text-muted">
                {provider.specialization} • {provider.departmentOrCategory}
              </p>
              <div className="banner-meta">
                <span className="meta-row">
                  <MapPin size={15} /> {provider.clinicOrLocation || 'Main Center'}
                </span>
                <span className="meta-row">
                  <Clock size={15} /> {provider.workStartTime?.slice(0, 5) || '09:00'} –{' '}
                  {provider.workEndTime?.slice(0, 5) || '18:00'} ({provider.avgServiceMinutes} min/slot)
                </span>
                <span className="meta-row">
                  <Star size={15} style={{ color: '#eab308' }} />{' '}
                  {provider.reviewCount > 0
                    ? `${provider.averageRating} ★ (${provider.reviewCount} reviews)`
                    : 'New Provider'}
                </span>
              </div>
              {provider.workingDays && (
                <p className="text-muted" style={{ fontSize: '0.8rem', marginTop: '6px' }}>
                  Working Days: {provider.workingDays.split(',').map((d) => d.slice(0, 3)).join(', ')}
                  {provider.breaks?.length > 0 &&
                    ` • Breaks: ${provider.breaks
                      .map((b) => `${b.startTime?.slice(0, 5)}-${b.endTime?.slice(0, 5)}`)
                      .join(', ')}`}
                </p>
              )}
            </div>
          </div>

          <div style={{ display: 'flex', gap: '8px', alignItems: 'center', flexWrap: 'wrap' }}>
            {selectedDate && (
              <button
                type="button"
                className="btn btn-outline btn-sm"
                onClick={() => {
                  setSelectedDate('');
                  setSelectedDayMeta(null);
                  loadSlots('');
                }}
              >
                Show All Upcoming Dates
              </button>
            )}
          </div>
        </div>
      )}

      {/* Expected Crowd Forecast & Workload Alternative Banner */}
      {crowdInsight && (
        <div className="card" style={{ marginTop: '16px' }}>
          <div className="table-header-bar" style={{ marginBottom: '10px' }}>
            <div>
              <h3 className="edoc-panel-title">Smart Crowd & Time-Window Forecast</h3>
              <p className="edoc-panel-sub">
                {crowdInsight.lessCrowdedRecommendation} • Est. wait today ~{crowdInsight.predictedWaitMinutes} mins
              </p>
            </div>
            <span
              className={`badge ${
                crowdInsight.expectedCrowdLevel === 'HIGH'
                  ? 'badge-danger'
                  : crowdInsight.expectedCrowdLevel === 'MODERATE'
                    ? 'badge-warning'
                    : 'badge-success'
              }`}
            >
              {crowdInsight.expectedCrowdLevel} CROWD ({crowdInsight.workloadPct}% capacity)
            </span>
          </div>

          {crowdInsight.hourlyWindows?.length > 0 && (
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: '10px' }}>
              {crowdInsight.hourlyWindows.map((w) => (
                <div
                  key={w.windowLabel}
                  style={{
                    padding: '10px',
                    borderRadius: '8px',
                    background: 'var(--bg-muted)',
                    border: '1px solid var(--border-color)',
                    fontSize: '0.82rem',
                  }}
                >
                  <div style={{ fontWeight: 600 }}>{w.windowLabel}</div>
                  <div style={{ marginTop: '4px', display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                    <span className="text-muted">Crowd:</span>
                    <span
                      className={`badge ${
                        w.expectedCrowd === 'High'
                          ? 'badge-danger'
                          : w.expectedCrowd === 'Moderate'
                            ? 'badge-warning'
                            : 'badge-success'
                      }`}
                    >
                      {w.expectedCrowd}
                    </span>
                  </div>
                </div>
              ))}
            </div>
          )}

          {crowdInsight.recommendedAlternativeProviderId && (
            <div className="alert alert-info" style={{ marginTop: '12px', justifyContent: 'space-between', flexWrap: 'wrap', gap: '8px' }}>
              <span>{crowdInsight.alternativeReason}</span>
              <Link
                to={`/customer/providers/${crowdInsight.recommendedAlternativeProviderId}/slots`}
                className="btn btn-outline btn-sm"
              >
                Switch to {crowdInsight.recommendedAlternativeProviderName}
              </Link>
            </div>
          )}
        </div>
      )}

      {/* Interactive Monthly Availability Calendar */}
      <div className="card" style={{ marginTop: '20px' }}>
        <AvailabilityCalendar
          year={calendarYear}
          month={calendarMonth}
          days={calendarDays}
          selectedDate={selectedDate}
          onSelectDate={handleSelectCalendarDay}
          onMonthChange={handleMonthChange}
          loading={calendarLoading}
        />
      </div>

      {selectedDayMeta && selectedDayMeta.dayState === 'UNAVAILABLE' && (
        <div className="alert alert-danger" style={{ marginTop: '16px' }}>
          <AlertCircle size={16} />
          <span>
            <strong>{selectedDayMeta.date}:</strong> {selectedDayMeta.statusReason}
          </span>
        </div>
      )}

      {notice && (
        <div className="alert alert-success" style={{ marginTop: '16px' }}>
          <CheckCircle2 size={16} />
          <span>{notice}</span>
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
          <p className="text-muted">Loading time slots...</p>
        </div>
      ) : slots.length === 0 ? (
        <div style={{ marginTop: '20px' }}>
          <EmptyState
            icon={Calendar}
            title={`No available slots on ${selectedDate || 'upcoming dates'}`}
            description="Select another green/orange date from the calendar above, or join the Smart Waiting List for this date."
            action={
              <div style={{ display: 'flex', gap: '10px', justifyContent: 'center', flexWrap: 'wrap' }}>
                <input
                  type="date"
                  min={todayStr()}
                  value={waitlistDate}
                  onChange={(e) => setWaitlistDate(e.target.value)}
                  className="compact-input"
                />
                <button
                  type="button"
                  className="btn btn-primary"
                  disabled={joiningId === 'date'}
                  onClick={handleJoinDateWaitlist}
                >
                  <Sparkles size={16} />
                  {joiningId === 'date' ? 'Joining...' : 'Join Date Waiting List'}
                </button>
              </div>
            }
          />
        </div>
      ) : (
        <>
          {openSlotsCount === 0 && (
            <div className="card table-header-bar" style={{ marginTop: '20px' }}>
              <div>
                <strong>All shown slots are currently full or blocked.</strong>
                <p className="text-muted">Join the Smart Waiting List to get auto-notified on cancellations.</p>
              </div>
              <div style={{ display: 'flex', gap: '8px', alignItems: 'center' }}>
                <input
                  type="date"
                  min={todayStr()}
                  value={waitlistDate}
                  onChange={(e) => setWaitlistDate(e.target.value)}
                  className="compact-input"
                />
                <button
                  type="button"
                  className="btn btn-primary btn-sm"
                  disabled={joiningId === 'date'}
                  onClick={handleJoinDateWaitlist}
                >
                  <Sparkles size={15} /> Join Waiting List
                </button>
              </div>
            </div>
          )}

          <div className="card" style={{ marginTop: '20px' }}>
            <div className="table-header-bar">
              <div>
                <h3 className="edoc-panel-title">
                  Time Slots {selectedDate ? `for ${selectedDate}` : '(All Upcoming)'}
                </h3>
                <p className="edoc-panel-sub">
                  Choose any open slot to lock your token & generate your QR Digital Pass
                </p>
              </div>
              <span className="badge badge-success">{openSlotsCount} Open</span>
            </div>

            <div className="slot-grid" style={{ marginTop: '14px' }}>
              {slots.map((slot) => (
                <div key={slot.id} className="card slot-card">
                  <div className="slot-card-head">
                    <span className="slot-date">{slot.slotDate}</span>
                    <StatusBadge status={slot.status} />
                  </div>

                  <div className="slot-time">
                    {slot.startTime?.slice(0, 5)} – {slot.endTime?.slice(0, 5)}
                  </div>

                  <p className="text-muted" style={{ marginTop: '6px' }}>
                    Capacity: {slot.remainingCapacity} of {slot.maxCapacity} seats open
                  </p>

                  <div style={{ marginTop: '14px' }}>
                    {slot.status === 'AVAILABLE' ? (
                      <button
                        type="button"
                        className="btn btn-primary btn-full"
                        onClick={() => navigate(`/customer/book/${slot.id}`)}
                      >
                        Book Appointment
                      </button>
                    ) : slot.status === 'FULL' ? (
                      <button
                        type="button"
                        className="btn btn-outline btn-full"
                        disabled={joiningId === slot.id}
                        onClick={() => handleJoinSlotWaitlist(slot)}
                      >
                        <Sparkles size={15} />
                        {joiningId === slot.id ? 'Joining...' : 'Join Waiting List'}
                      </button>
                    ) : (
                      <button type="button" className="btn btn-outline btn-full" disabled>
                        Unavailable (Blocked)
                      </button>
                    )}
                  </div>
                </div>
              ))}
            </div>
          </div>
        </>
      )}

      {reviews.length > 0 && (
        <div className="card" style={{ marginTop: '24px' }}>
          <h3 className="edoc-panel-title">Patient / Customer Reviews ({reviews.length})</h3>
          <div className="notif-list">
            {reviews.map((rev) => (
              <div key={rev.id} className="notif-item">
                <div>
                  <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
                    <strong>{rev.customerName}</strong>
                    <span className="rating-pill">
                      <Star size={12} /> {rev.rating}/5
                    </span>
                  </div>
                  {rev.comment && (
                    <p className="text-muted" style={{ marginTop: '6px' }}>
                      {rev.comment}
                    </p>
                  )}
                </div>
                <span className="text-muted" style={{ fontSize: '0.78rem' }}>
                  {rev.createdAt ? new Date(rev.createdAt).toLocaleDateString() : ''}
                </span>
              </div>
            ))}
          </div>
        </div>
      )}
    </DashboardLayout>
  );
}
