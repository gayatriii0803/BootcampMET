import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { CheckCircle2, AlertCircle, Search, XCircle } from 'lucide-react';
import DashboardLayout from '../../components/DashboardLayout';
import StatusBadge from '../../components/StatusBadge';
import UserAvatar from '../../components/UserAvatar';
import { adminNavItems } from '../../components/navConfig';
import {
  getAdminAppointmentsApi,
  getAdminProvidersApi,
  getAdminUsersApi,
  toggleAdminProviderAvailabilityApi,
  toggleAdminUserStatusApi,
  updateAdminUserRestrictionApi,
} from '../../api/adminApi';
import { cancelAppointmentApi } from '../../api/appointmentApi';
import { useAuth } from '../../context/AuthContext';

export default function UserProviderManagementPage() {
  const { user: currentUser } = useAuth();
  const [searchParams] = useSearchParams();
  const [tab, setTab] = useState('users');
  const [users, setUsers] = useState([]);
  const [providers, setProviders] = useState([]);
  const [appointments, setAppointments] = useState([]);
  const [search, setSearch] = useState(searchParams.get('q') || '');
  const [bookingStatusFilter, setBookingStatusFilter] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [success, setSuccess] = useState('');
  const [error, setError] = useState('');

  const loadAll = async () => {
    setLoading(true);
    setError('');
    try {
      const [uRes, pRes, aRes] = await Promise.all([
        getAdminUsersApi(),
        getAdminProvidersApi(),
        getAdminAppointmentsApi(),
      ]);
      setUsers(uRes.data || []);
      setProviders(pRes.data || []);
      setAppointments(aRes.data || []);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load management data');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAll();
  }, []);

  useEffect(() => {
    const qParam = searchParams.get('q');
    if (qParam !== null) {
      setSearch(qParam);
    }
  }, [searchParams]);

  const handleToggleUser = async (targetUser) => {
    setSuccess('');
    setError('');
    try {
      await toggleAdminUserStatusApi(targetUser.id, !targetUser.isActive);
      setSuccess(`User ${targetUser.email} updated`);
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to update user status');
    }
  };

  const handleToggleRestriction = async (targetUser) => {
    const nextRestricted = !targetUser.bookingRestricted;
    let reason = '';
    if (nextRestricted) {
      reason =
        window.prompt(
          `Optional booking restriction reason for ${targetUser.fullName}:`,
          'Repeated no-shows'
        ) ?? 'Repeated no-shows';
    }
    setSuccess('');
    setError('');
    try {
      await updateAdminUserRestrictionApi(targetUser.id, nextRestricted, reason);
      setSuccess(
        nextRestricted
          ? `Booking cap applied to ${targetUser.email}`
          : `Booking restriction cleared for ${targetUser.email}`
      );
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to update booking restriction');
    }
  };

  const handleToggleProvider = async (prov) => {
    setSuccess('');
    setError('');
    try {
      await toggleAdminProviderAvailabilityApi(prov.id, !prov.isAvailable);
      setSuccess(`Provider ${prov.fullName} availability updated`);
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to update provider');
    }
  };

  const handleCancelAppointment = async (appt) => {
    if (!window.confirm(`Cancel appointment ${appt.bookingReference}?`)) return;
    setSuccess('');
    setError('');
    try {
      await cancelAppointmentApi(appt.id);
      setSuccess(`Appointment ${appt.bookingReference} cancelled`);
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to cancel appointment');
    }
  };

  const q = search.trim().toLowerCase();
  const filteredUsers = users.filter(
    (u) =>
      !q ||
      u.fullName.toLowerCase().includes(q) ||
      u.email.toLowerCase().includes(q) ||
      u.role.toLowerCase().includes(q)
  );
  const filteredProviders = providers.filter(
    (p) =>
      !q ||
      p.fullName.toLowerCase().includes(q) ||
      p.specialization.toLowerCase().includes(q) ||
      p.departmentOrCategory.toLowerCase().includes(q)
  );
  const filteredAppts = appointments.filter(
    (a) =>
      (bookingStatusFilter === 'ALL' || a.status === bookingStatusFilter) &&
      (!q ||
        a.bookingReference.toLowerCase().includes(q) ||
        a.customerName.toLowerCase().includes(q) ||
        a.providerName.toLowerCase().includes(q))
  );

  return (
    <DashboardLayout
      title="Users, Providers & Appointments"
      subtitle="Manage user access, provider availability, and platform bookings"
      navItems={adminNavItems}
    >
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

      <div className="card filter-bar">
        <div className="tab-switch" style={{ marginBottom: 0, minWidth: '340px', gridTemplateColumns: 'repeat(3, 1fr)' }}>
          <button
            type="button"
            className={`tab-btn ${tab === 'users' ? 'tab-btn-active' : ''}`}
            onClick={() => setTab('users')}
          >
            Users ({users.length})
          </button>
          <button
            type="button"
            className={`tab-btn ${tab === 'providers' ? 'tab-btn-active' : ''}`}
            onClick={() => setTab('providers')}
          >
            Providers ({providers.length})
          </button>
          <button
            type="button"
            className={`tab-btn ${tab === 'appointments' ? 'tab-btn-active' : ''}`}
            onClick={() => setTab('appointments')}
          >
            Bookings ({appointments.length})
          </button>
        </div>

        <div className="search-input-wrap">
          <Search size={16} className="search-icon" />
          <input
            type="text"
            placeholder="Filter by name, email, specialization, or booking ref..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
        </div>

        {tab === 'appointments' && (
          <select
            className="compact-input"
            value={bookingStatusFilter}
            onChange={(e) => setBookingStatusFilter(e.target.value)}
            aria-label="Filter bookings by status"
          >
            <option value="ALL">All Statuses</option>
            <option value="BOOKED">Booked</option>
            <option value="CHECKED_IN">Checked In</option>
            <option value="IN_PROGRESS">In Progress</option>
            <option value="COMPLETED">Completed</option>
            <option value="CANCELLED">Cancelled</option>
          </select>
        )}
      </div>

      <div className="card" style={{ marginTop: '20px' }}>
        {loading ? (
          <p className="text-muted">Loading records...</p>
        ) : tab === 'users' ? (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Name</th>
                  <th>Email</th>
                  <th>Phone</th>
                  <th>Role</th>
                  <th>No-Show Risk</th>
                  <th>Status</th>
                  <th style={{ textAlign: 'right' }}>Action</th>
                </tr>
              </thead>
              <tbody>
                {filteredUsers.map((u) => (
                  <tr key={u.id}>
                    <td>
                      <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
                        <UserAvatar src={u.profileImageUrl} name={u.fullName} size={32} />
                        <div>
                          <strong>{u.fullName}</strong>
                          {u.bookingRestricted && (
                            <div>
                              <span className="badge badge-danger" style={{ marginTop: '3px' }}>
                                Booking Cap Active
                              </span>
                            </div>
                          )}
                        </div>
                      </div>
                    </td>
                    <td>{u.email}</td>
                    <td>{u.phone || '-'}</td>
                    <td>
                      <span className="badge badge-brand">{u.role}</span>
                    </td>
                    <td>
                      {u.role === 'CUSTOMER' ? (
                        <div>
                          <span
                            className={`badge ${
                              u.riskLevel === 'HIGH'
                                ? 'badge-danger'
                                : u.riskLevel === 'MEDIUM'
                                  ? 'badge-warning'
                                  : 'badge-success'
                            }`}
                          >
                            {u.riskLevel || 'LOW'} ({u.riskScore ?? 0})
                          </span>
                          <div className="text-muted" style={{ fontSize: '0.75rem', marginTop: '2px' }}>
                            {u.noShowCount ?? 0} no-shows
                          </div>
                        </div>
                      ) : (
                        <span className="text-muted">-</span>
                      )}
                    </td>
                    <td>
                      <span className={`badge ${u.isActive ? 'badge-success' : 'badge-danger'}`}>
                        {u.isActive ? 'Active' : 'Disabled'}
                      </span>
                    </td>
                    <td style={{ textAlign: 'right' }}>
                      <div className="action-group" style={{ justifyContent: 'flex-end' }}>
                        {u.role === 'CUSTOMER' && (
                          <button
                            type="button"
                            className={`btn btn-sm ${
                              u.bookingRestricted ? 'btn-soft-primary' : 'btn-danger-outline'
                            }`}
                            onClick={() => handleToggleRestriction(u)}
                          >
                            {u.bookingRestricted ? 'Unrestrict' : 'Restrict'}
                          </button>
                        )}
                        <button
                          type="button"
                          className="btn btn-outline btn-sm"
                          disabled={u.id === currentUser?.id}
                          onClick={() => handleToggleUser(u)}
                        >
                          {u.isActive ? 'Disable' : 'Activate'}
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : tab === 'providers' ? (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Provider</th>
                  <th>Specialization</th>
                  <th>Category</th>
                  <th>Avg. Mins</th>
                  <th>Open Slots</th>
                  <th>Availability</th>
                  <th style={{ textAlign: 'right' }}>Action</th>
                </tr>
              </thead>
              <tbody>
                {filteredProviders.map((p) => (
                  <tr key={p.id}>
                    <td>
                      <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
                        <UserAvatar src={p.profileImageUrl} name={p.fullName} size={32} />
                        <div>
                          <strong>{p.fullName}</strong>
                          <div className="text-muted" style={{ fontSize: '0.8rem' }}>
                            {p.email}
                          </div>
                        </div>
                      </div>
                    </td>
                    <td>{p.specialization}</td>
                    <td>{p.departmentOrCategory}</td>
                    <td>{p.avgServiceMinutes} mins</td>
                    <td>{p.availableSlotCount}</td>
                    <td>
                      <span className={`badge ${p.isAvailable ? 'badge-success' : 'badge-danger'}`}>
                        {p.isAvailable ? 'Available' : 'Paused'}
                      </span>
                    </td>
                    <td style={{ textAlign: 'right' }}>
                      <button
                        type="button"
                        className="btn btn-outline btn-sm"
                        onClick={() => handleToggleProvider(p)}
                      >
                        {p.isAvailable ? 'Pause' : 'Enable'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Ref & Token</th>
                  <th>Customer</th>
                  <th>Provider</th>
                  <th>Date & Time</th>
                  <th>Status</th>
                  <th style={{ textAlign: 'right' }}>Action</th>
                </tr>
              </thead>
              <tbody>
                {filteredAppts.map((a) => {
                  const canCancel = a.status === 'BOOKED' || a.status === 'CHECKED_IN';
                  return (
                    <tr key={a.id}>
                      <td>
                        <span className="ref-chip">{a.bookingReference}</span>
                        <div className="text-muted" style={{ fontSize: '0.8rem', marginTop: '4px' }}>
                          Token #{a.tokenNumber}
                        </div>
                      </td>
                      <td>{a.customerName}</td>
                      <td>{a.providerName}</td>
                      <td>
                        {a.slotDate} ({a.startTime?.slice(0, 5)})
                      </td>
                      <td>
                        <StatusBadge status={a.status} />
                      </td>
                      <td style={{ textAlign: 'right' }}>
                        {canCancel && (
                          <button
                            type="button"
                            className="btn btn-danger-outline btn-sm"
                            onClick={() => handleCancelAppointment(a)}
                          >
                            <XCircle size={14} /> Cancel
                          </button>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </DashboardLayout>
  );
}
