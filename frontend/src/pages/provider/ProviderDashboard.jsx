import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  CalendarClock,
  CheckCircle2,
  AlertCircle,
  Users,
  Clock,
  Star,
  QrCode,
  Megaphone,
} from 'lucide-react';
import DashboardLayout from '../../components/DashboardLayout';
import StatusBadge from '../../components/StatusBadge';
import QrScannerModal from '../../components/QrScannerModal';
import { providerNavItems } from '../../components/navConfig';
import { getMyProviderProfileApi, updateMyProviderProfileApi } from '../../api/providerApi';
import { getBranchesApi } from '../../api/branchApi';
import { getProviderAppointmentsApi } from '../../api/appointmentApi';
import { getMySlotsApi } from '../../api/slotApi';
import { getProviderReviewsApi } from '../../api/reviewApi';
import { useQueueRealtime } from '../../hooks/useQueueRealtime';

export default function ProviderDashboard() {
  const [profile, setProfile] = useState(null);
  const [appointments, setAppointments] = useState([]);
  const [slots, setSlots] = useState([]);
  const [reviews, setReviews] = useState([]);
  const [branches, setBranches] = useState([]);
  const [qrOpen, setQrOpen] = useState(false);
  const [form, setForm] = useState({
    specialization: '',
    departmentOrCategory: '',
    clinicOrLocation: '',
    branchId: '',
    consultationFee: 500,
    avgServiceMinutes: 15,
    bio: '',
    isAvailable: true,
  });
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [success, setSuccess] = useState('');
  const [error, setError] = useState('');

  const fetchProfile = async () => {
    try {
      const [res, apptRes, slotRes, branchRes] = await Promise.all([
        getMyProviderProfileApi(),
        getProviderAppointmentsApi(),
        getMySlotsApi(),
        getBranchesApi({ activeOnly: true }).catch(() => ({ data: [] })),
      ]);
      const data = res.data;
      setProfile(data);
      setAppointments(apptRes.data || []);
      setSlots(slotRes.data || []);
      setBranches(branchRes.data || []);
      if (data?.id) {
        const revRes = await getProviderReviewsApi(data.id).catch(() => ({ data: [] }));
        setReviews(revRes.data || []);
      }
      setForm({
        specialization: data.specialization || '',
        departmentOrCategory: data.departmentOrCategory || '',
        clinicOrLocation: data.clinicOrLocation || '',
        branchId: data.branchId ? String(data.branchId) : '',
        consultationFee: data.consultationFee ?? 500,
        avgServiceMinutes: data.avgServiceMinutes || 15,
        bio: data.bio || '',
        isAvailable: Boolean(data.isAvailable),
      });
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load provider profile');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchProfile();
  }, []);

  useQueueRealtime(() => fetchProfile(), true);

  const handleSave = async (e) => {
    e.preventDefault();
    setSaving(true);
    setSuccess('');
    setError('');
    try {
      const res = await updateMyProviderProfileApi({
        ...form,
        branchId: form.branchId ? Number(form.branchId) : null,
        consultationFee: Number(form.consultationFee) || 500,
        avgServiceMinutes: Number(form.avgServiceMinutes),
      });
      setProfile(res.data);
      setSuccess('Provider profile updated successfully');
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to update profile');
    } finally {
      setSaving(false);
    }
  };

  const activeAppts = appointments.filter((a) =>
    ['BOOKED', 'CHECKED_IN', 'WAITING', 'SERVING', 'IN_PROGRESS'].includes(a.status)
  );

  return (
    <DashboardLayout
      title={profile ? `Provider Portal — ${profile.fullName}` : 'Provider Portal'}
      subtitle="Manage your schedule, QR check-ins, live queue, and public service profile"
      navItems={providerNavItems}
    >
      <div
        className="card"
        style={{
          marginBottom: '20px',
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'center',
          gap: '12px',
          flexWrap: 'wrap',
        }}
      >
        <div>
          <strong>Quick Queue & Check-In Actions</strong>
          <p className="text-muted" style={{ fontSize: '0.84rem' }}>
            Scan customer QR passes to check them in instantly or jump into the live queue console
          </p>
        </div>
        <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap' }}>
          <button type="button" className="btn btn-primary btn-sm" onClick={() => setQrOpen(true)}>
            <QrCode size={15} /> Scan QR Check-In
          </button>
          <Link to="/provider/queue" className="btn btn-soft-primary btn-sm">
            <Megaphone size={15} /> Open Live Queue Console
          </Link>
        </div>
      </div>
      <div className="edoc-stats-grid">
        <div className="card edoc-kpi-card">
          <div>
            <div className="edoc-kpi-num">{profile?.availableSlotCount ?? 0}</div>
            <div className="edoc-kpi-label">Open Slots</div>
          </div>
          <div className="edoc-kpi-icon">
            <CalendarClock size={22} />
          </div>
        </div>

        <div className="card edoc-kpi-card">
          <div>
            <div className="edoc-kpi-num">{activeAppts.length}</div>
            <div className="edoc-kpi-label">Active Queue</div>
          </div>
          <div className="edoc-kpi-icon">
            <Users size={22} />
          </div>
        </div>

        <div className="card edoc-kpi-card">
          <div>
            <div className="edoc-kpi-num">{profile?.avgServiceMinutes ?? 15}m</div>
            <div className="edoc-kpi-label">Avg. Duration</div>
          </div>
          <div className="edoc-kpi-icon">
            <Clock size={22} />
          </div>
        </div>

        <div className="card edoc-kpi-card">
          <div>
            <div className="edoc-kpi-num">
              {profile?.reviewCount > 0 ? `${profile.averageRating}★` : 'New'}
            </div>
            <div className="edoc-kpi-label">{profile?.reviewCount ?? 0} Reviews</div>
          </div>
          <div className="edoc-kpi-icon">
            <Star size={22} />
          </div>
        </div>
      </div>

      <div className="edoc-split-grid">
        <div className="card edoc-panel">
          <div>
            <h3 className="edoc-panel-title">Upcoming Customer Appointments</h3>
            <p className="edoc-panel-sub">Active bookings waiting for check-in or consultation.</p>
          </div>

          {activeAppts.length === 0 ? (
            <p className="text-muted" style={{ marginTop: '16px' }}>
              No upcoming bookings right now.
            </p>
          ) : (
            <div className="table-wrap">
              <table className="data-table edoc-table">
                <thead>
                  <tr>
                    <th>Token</th>
                    <th>Customer</th>
                    <th>Date & Time</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {activeAppts.slice(0, 5).map((appt) => (
                    <tr key={appt.id}>
                      <td>
                        <span className="token-chip">#{appt.tokenNumber}</span>
                      </td>
                      <td>
                        <strong>{appt.customerName}</strong>
                        <div className="text-muted" style={{ fontSize: '0.76rem' }}>
                          {appt.bookingReference}
                        </div>
                      </td>
                      <td>
                        {appt.slotDate} ({appt.startTime?.slice(0, 5)})
                      </td>
                      <td>
                        <StatusBadge status={appt.status} />
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          <div className="edoc-panel-footer">
            <Link to="/provider/queue" className="btn btn-primary btn-full">
              Open Live Queue Console
            </Link>
          </div>
        </div>

        <div className="card edoc-panel">
          <div>
            <h3 className="edoc-panel-title">Upcoming Published Sessions</h3>
            <p className="edoc-panel-sub">Your upcoming time slots and remaining capacity.</p>
          </div>

          {slots.length === 0 ? (
            <p className="text-muted" style={{ marginTop: '16px' }}>
              No upcoming slots published yet.
            </p>
          ) : (
            <div className="table-wrap">
              <table className="data-table edoc-table">
                <thead>
                  <tr>
                    <th>Date</th>
                    <th>Time Window</th>
                    <th>Booked</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {slots.slice(0, 5).map((s) => (
                    <tr key={s.id}>
                      <td>{s.slotDate}</td>
                      <td>
                        {s.startTime?.slice(0, 5)} – {s.endTime?.slice(0, 5)}
                      </td>
                      <td>
                        {s.bookedCount} / {s.maxCapacity}
                      </td>
                      <td>
                        <StatusBadge status={s.status} />
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          <div className="edoc-panel-footer">
            <Link to="/provider/slots" className="btn btn-primary btn-full">
              Show all Sessions & Slots
            </Link>
          </div>
        </div>
      </div>

      <div className="card" style={{ marginTop: '24px' }}>
        <h3 className="edoc-panel-title">Edit Provider Profile</h3>
        <p className="edoc-panel-sub" style={{ marginBottom: '16px' }}>
          Customers see these details when searching and estimating queue wait times.
        </p>

        {success && (
          <div className="alert alert-success">
            <CheckCircle2 size={16} />
            <span>{success}</span>
          </div>
        )}
        {error && (
          <div className="alert alert-danger">
            <AlertCircle size={16} />
            <span>{error}</span>
          </div>
        )}

        {loading ? (
          <p className="text-muted">Loading profile...</p>
        ) : (
          <form onSubmit={handleSave} className="form-stack">
            <div className="form-row-2">
              <div className="form-group">
                <label>Specialization</label>
                <input
                  type="text"
                  value={form.specialization}
                  onChange={(e) => setForm({ ...form, specialization: e.target.value })}
                  required
                />
              </div>
              <div className="form-group">
                <label>Department / Category</label>
                <input
                  type="text"
                  value={form.departmentOrCategory}
                  onChange={(e) => setForm({ ...form, departmentOrCategory: e.target.value })}
                  required
                />
              </div>
            </div>

            <div className="form-row-2">
              <div className="form-group">
                <label>Clinic / Location</label>
                <input
                  type="text"
                  value={form.clinicOrLocation}
                  onChange={(e) => setForm({ ...form, clinicOrLocation: e.target.value })}
                />
              </div>
              <div className="form-group">
                <label>Avg. Service Duration (minutes)</label>
                <input
                  type="number"
                  min="5"
                  max="180"
                  value={form.avgServiceMinutes}
                  onChange={(e) => setForm({ ...form, avgServiceMinutes: e.target.value })}
                  required
                />
              </div>
            </div>

            <div className="form-row-2">
              <div className="form-group">
                <label>Service Branch</label>
                <select
                  value={form.branchId}
                  onChange={(e) => setForm({ ...form, branchId: e.target.value })}
                >
                  <option value="">-- Independent / Custom Location --</option>
                  {branches.map((b) => (
                    <option key={b.id} value={b.id}>
                      {b.name} ({b.city})
                    </option>
                  ))}
                </select>
              </div>
              <div className="form-group">
                <label>Consultation Fee (INR)</label>
                <input
                  type="number"
                  min="0"
                  step="50"
                  value={form.consultationFee}
                  onChange={(e) => setForm({ ...form, consultationFee: e.target.value })}
                />
              </div>
            </div>

            <div className="form-group">
              <label>Bio / Description</label>
              <textarea
                rows="3"
                value={form.bio}
                onChange={(e) => setForm({ ...form, bio: e.target.value })}
                placeholder="Describe your services..."
              />
            </div>

            <label className="checkbox-inline">
              <input
                type="checkbox"
                checked={form.isAvailable}
                onChange={(e) => setForm({ ...form, isAvailable: e.target.checked })}
              />
              <span>Accepting new appointments (Available)</span>
            </label>

            <div>
              <button type="submit" className="btn btn-primary" disabled={saving}>
                {saving ? 'Saving...' : 'Save Profile Changes'}
              </button>
            </div>
          </form>
        )}
      </div>

      <div className="card" style={{ marginTop: '24px' }}>
        <div className="table-header-bar">
          <div>
            <h3 className="edoc-panel-title">Recent Customer Reviews</h3>
            <p className="edoc-panel-sub">
              Feedback submitted by customers after completed appointments
            </p>
          </div>
          <span className="badge badge-info">
            <Star size={13} /> {reviews.length} Reviews
          </span>
        </div>

        {reviews.length === 0 ? (
          <p className="text-muted">No customer reviews yet.</p>
        ) : (
          <div className="review-list">
            {reviews.slice(0, 6).map((rev) => (
              <div key={rev.id} className="review-card">
                <div className="review-card-top">
                  <strong>{rev.customerName}</strong>
                  <span className="rating-pill">
                    <Star size={12} fill="currentColor" /> {rev.rating}.0
                  </span>
                </div>
                {rev.comment && (
                  <p className="text-secondary" style={{ marginTop: '6px', fontSize: '0.88rem' }}>
                    {rev.comment}
                  </p>
                )}
              </div>
            ))}
          </div>
        )}
      </div>
      <QrScannerModal
        open={qrOpen}
        onClose={() => setQrOpen(false)}
        onCheckInSuccess={() => fetchProfile()}
      />
    </DashboardLayout>
  );
}
