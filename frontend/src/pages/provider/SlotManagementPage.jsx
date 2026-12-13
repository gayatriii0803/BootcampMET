import { useEffect, useState } from 'react';
import {
  Plus,
  Sparkles,
  Lock,
  Unlock,
  Trash2,
  CheckCircle2,
  AlertCircle,
  Calendar,
  Coffee,
  CalendarOff,
  Save,
  Tag,
} from 'lucide-react';
import DashboardLayout from '../../components/DashboardLayout';
import StatusBadge from '../../components/StatusBadge';
import EmptyState from '../../components/EmptyState';
import AvailabilityCalendar from '../../components/AvailabilityCalendar';
import { providerNavItems } from '../../components/navConfig';
import {
  createSlotApi,
  deleteSlotApi,
  generateScheduleRangeApi,
  generateSlotsApi,
  getMySlotsApi,
  getProviderCalendarApi,
  updateSlotStatusApi,
} from '../../api/slotApi';
import {
  addProviderBreakApi,
  addProviderHolidayApi,
  addServiceOfferingApi,
  applyProviderLeaveApi,
  cancelProviderLeaveApi,
  deleteProviderBreakApi,
  deleteProviderHolidayApi,
  getMyLeavesApi,
  getMyProviderProfileApi,
  getMyServicesApi,
  toggleServiceOfferingApi,
  updateMyProviderProfileApi,
} from '../../api/providerApi';
import { getProviderAppointmentsApi } from '../../api/appointmentApi';

const todayStr = () => new Date().toISOString().split('T')[0];
const plusDaysStr = (days) => {
  const d = new Date();
  d.setDate(d.getDate() + days);
  return d.toISOString().split('T')[0];
};

const ALL_WEEKDAYS = [
  'MONDAY',
  'TUESDAY',
  'WEDNESDAY',
  'THURSDAY',
  'FRIDAY',
  'SATURDAY',
  'SUNDAY',
];

export default function SlotManagementPage() {
  const now = new Date();
  const [slots, setSlots] = useState([]);
  const [appointments, setAppointments] = useState([]);
  const [profile, setProfile] = useState(null);
  const [filterDate, setFilterDate] = useState('');
  const [activeTab, setActiveTab] = useState('single');
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [success, setSuccess] = useState('');
  const [error, setError] = useState('');

  // Calendar preview state
  const [calYear, setCalYear] = useState(now.getFullYear());
  const [calMonth, setCalMonth] = useState(now.getMonth() + 1);
  const [calDays, setCalDays] = useState([]);

  // Single & Bulk slot forms
  const [singleForm, setSingleForm] = useState({
    slotDate: todayStr(),
    startTime: '09:00',
    endTime: '09:30',
    maxCapacity: 1,
  });

  const [bulkForm, setBulkForm] = useState({
    slotDate: todayStr(),
    rangeStartTime: '10:00',
    rangeEndTime: '13:00',
    slotDurationMinutes: 30,
    maxCapacity: 2,
  });

  // Weekly Schedule Settings + Breaks + Holidays
  const [scheduleForm, setScheduleForm] = useState({
    workingDays: [...ALL_WEEKDAYS],
    workStartTime: '09:00',
    workEndTime: '18:00',
    avgServiceMinutes: 30,
    maxDailyAppointments: 40,
  });

  const [rangeForm, setRangeForm] = useState({
    startDate: todayStr(),
    endDate: plusDaysStr(6),
    slotDurationMinutes: 30,
    maxCapacity: 2,
  });

  const [breakForm, setBreakForm] = useState({
    label: 'Lunch Break',
    startTime: '13:00',
    endTime: '14:00',
  });

  const [holidayForm, setHolidayForm] = useState({
    holidayDate: plusDaysStr(1),
    reason: 'Clinic Holiday / Leave',
  });

  const [leaves, setLeaves] = useState([]);
  const [services, setServices] = useState([]);
  const [serviceForm, setServiceForm] = useState({
    name: '',
    description: '',
    durationMinutes: 15,
    price: 500,
  });
  const [leaveForm, setLeaveForm] = useState({
    leaveType: 'PLANNED_LEAVE',
    startDate: plusDaysStr(1),
    endDate: plusDaysStr(1),
    startTime: '',
    endTime: '',
    reason: '',
  });

  const loadCalendar = async (provId, y = calYear, m = calMonth) => {
    if (!provId) return;
    try {
      const res = await getProviderCalendarApi(provId, y, m);
      setCalDays(res.data?.days || []);
    } catch {
      setCalDays([]);
    }
  };

  const loadAll = async (dateVal = filterDate) => {
    setLoading(true);
    try {
      const [slotRes, provRes, apptRes, leaveRes, svcRes] = await Promise.all([
        getMySlotsApi(dateVal || undefined),
        getMyProviderProfileApi(),
        getProviderAppointmentsApi(dateVal || undefined),
        getMyLeavesApi().catch(() => ({ data: [] })),
        getMyServicesApi().catch(() => ({ data: [] })),
      ]);
      setSlots(slotRes.data || []);
      setAppointments(apptRes.data || []);
      setLeaves(leaveRes.data || []);
      setServices(svcRes.data || []);
      const p = provRes.data;
      setProfile(p);

      const daysArr = (p.workingDays || ALL_WEEKDAYS.join(','))
        .split(',')
        .map((d) => d.trim().toUpperCase())
        .filter(Boolean);
      setScheduleForm({
        workingDays: daysArr.length ? daysArr : [...ALL_WEEKDAYS],
        workStartTime: p.workStartTime?.slice(0, 5) || '09:00',
        workEndTime: p.workEndTime?.slice(0, 5) || '18:00',
        avgServiceMinutes: p.avgServiceMinutes || 30,
        maxDailyAppointments: p.maxDailyAppointments || 40,
      });
      setRangeForm((r) => ({ ...r, slotDurationMinutes: p.avgServiceMinutes || 30 }));
      await loadCalendar(p.id, calYear, calMonth);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load slots & schedule');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAll('');
  }, []);

  const handleCreateSingle = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    setSuccess('');
    setError('');
    try {
      await createSlotApi({
        ...singleForm,
        maxCapacity: Number(singleForm.maxCapacity),
      });
      setSuccess('Time slot created successfully');
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to create slot');
    } finally {
      setSubmitting(false);
    }
  };

  const handleGenerateBulk = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    setSuccess('');
    setError('');
    try {
      const res = await generateSlotsApi({
        ...bulkForm,
        slotDurationMinutes: Number(bulkForm.slotDurationMinutes),
        maxCapacity: Number(bulkForm.maxCapacity),
      });
      setSuccess(res.message || 'Slots generated successfully');
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to generate slots');
    } finally {
      setSubmitting(false);
    }
  };

  const handleSaveSchedule = async (e) => {
    e.preventDefault();
    if (!profile) return;
    setSubmitting(true);
    setSuccess('');
    setError('');
    try {
      await updateMyProviderProfileApi({
        specialization: profile.specialization,
        departmentOrCategory: profile.departmentOrCategory,
        clinicOrLocation: profile.clinicOrLocation || '',
        avgServiceMinutes: Number(scheduleForm.avgServiceMinutes),
        bio: profile.bio || '',
        isAvailable: Boolean(profile.isAvailable),
        workingDays: scheduleForm.workingDays.join(','),
        workStartTime: scheduleForm.workStartTime,
        workEndTime: scheduleForm.workEndTime,
        maxDailyAppointments: Number(scheduleForm.maxDailyAppointments),
      });
      setSuccess('Weekly calendar rules & working hours saved! Customer booking calendar updated.');
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to save schedule settings');
    } finally {
      setSubmitting(false);
    }
  };

  const handleAutoGenerateRange = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    setSuccess('');
    setError('');
    try {
      const res = await generateScheduleRangeApi({
        ...rangeForm,
        slotDurationMinutes: Number(rangeForm.slotDurationMinutes),
        maxCapacity: Number(rangeForm.maxCapacity),
      });
      setSuccess(res.message || 'Auto-generated schedule slots (skipping breaks & holidays)');
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Could not auto-generate range');
    } finally {
      setSubmitting(false);
    }
  };

  const handleAddBreak = async (e) => {
    e.preventDefault();
    setSuccess('');
    setError('');
    try {
      await addProviderBreakApi(breakForm);
      setSuccess(`Break "${breakForm.label}" added (${breakForm.startTime}–${breakForm.endTime})`);
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to add break');
    }
  };

  const handleDeleteBreak = async (breakId) => {
    setError('');
    setSuccess('');
    try {
      await deleteProviderBreakApi(breakId);
      setSuccess('Break removed');
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to remove break');
    }
  };

  const handleAddHoliday = async (e) => {
    e.preventDefault();
    setSuccess('');
    setError('');
    try {
      await addProviderHolidayApi(holidayForm);
      setSuccess(`Marked ${holidayForm.holidayDate} as Holiday / Blocked date`);
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to mark holiday');
    }
  };

  const handleDeleteHoliday = async (holidayId) => {
    setError('');
    setSuccess('');
    try {
      await deleteProviderHolidayApi(holidayId);
      setSuccess('Holiday removed');
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to remove holiday');
    }
  };

  const toggleWorkingDay = (day) => {
    setScheduleForm((prev) => {
      const exists = prev.workingDays.includes(day);
      const next = exists
        ? prev.workingDays.filter((d) => d !== day)
        : [...prev.workingDays, day];
      return { ...prev, workingDays: next };
    });
  };

  const handleToggleBlock = async (slot) => {
    setError('');
    setSuccess('');
    const nextStatus = slot.status === 'BLOCKED' ? 'AVAILABLE' : 'BLOCKED';
    try {
      await updateSlotStatusApi(slot.id, nextStatus);
      setSuccess(`Slot ${slot.startTime.slice(0, 5)} updated to ${nextStatus}`);
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to update slot status');
    }
  };

  const handleDelete = async (slotId) => {
    setError('');
    setSuccess('');
    try {
      await deleteSlotApi(slotId);
      setSuccess('Slot deleted');
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to delete slot');
    }
  };

  const handleApplyLeave = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    setError('');
    setSuccess('');
    try {
      const payload = {
        leaveType: leaveForm.leaveType,
        startDate: leaveForm.startDate,
        endDate: leaveForm.endDate,
        startTime: leaveForm.startTime ? leaveForm.startTime : null,
        endTime: leaveForm.endTime ? leaveForm.endTime : null,
        reason: leaveForm.reason,
      };
      const res = await applyProviderLeaveApi(payload);
      const count = res.data?.affectedAppointmentsCount || 0;
      setSuccess(
        count > 0
          ? `Leave saved! ${count} existing customer appointment(s) were notified with rescheduling & alternative provider options (not cancelled).`
          : 'Leave / Emergency unavailability saved and calendar blocked.'
      );
      setLeaveForm({
        leaveType: 'PLANNED_LEAVE',
        startDate: plusDaysStr(1),
        endDate: plusDaysStr(1),
        startTime: '',
        endTime: '',
        reason: '',
      });
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to apply leave');
    } finally {
      setSubmitting(false);
    }
  };

  const handleCancelLeave = async (leaveId) => {
    setError('');
    setSuccess('');
    try {
      await cancelProviderLeaveApi(leaveId);
      setSuccess('Leave cancelled and schedule re-opened.');
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to cancel leave');
    }
  };

  const handleAddService = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    try {
      await addServiceOfferingApi({
        name: serviceForm.name,
        description: serviceForm.description,
        durationMinutes: Number(serviceForm.durationMinutes),
        price: Number(serviceForm.price),
      });
      setServiceForm({ name: '', description: '', durationMinutes: 15, price: 500 });
      setSuccess('Service offering added to your catalog!');
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to add service');
    }
  };

  const handleToggleService = async (svc) => {
    setError('');
    setSuccess('');
    try {
      await toggleServiceOfferingApi(svc.id, !svc.isActive);
      setSuccess(`Service "${svc.name}" ${svc.isActive ? 'disabled' : 'enabled'}`);
      await loadAll();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to toggle service');
    }
  };

  return (
    <DashboardLayout
      title="Calendar, Sessions & Slot Management"
      subtitle="Configure weekly working days, breaks, holidays, and generate appointment slots"
      navItems={providerNavItems}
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

      <div className="card">
        <div className="tab-switch" style={{ maxWidth: '880px', gridTemplateColumns: 'repeat(5, 1fr)' }}>
          <button
            type="button"
            className={`tab-btn ${activeTab === 'single' ? 'tab-btn-active' : ''}`}
            onClick={() => setActiveTab('single')}
          >
            Single Slot
          </button>
          <button
            type="button"
            className={`tab-btn ${activeTab === 'bulk' ? 'tab-btn-active' : ''}`}
            onClick={() => setActiveTab('bulk')}
          >
            Bulk Generator
          </button>
          <button
            type="button"
            className={`tab-btn ${activeTab === 'schedule' ? 'tab-btn-active' : ''}`}
            onClick={() => setActiveTab('schedule')}
          >
            Schedule & Holidays
          </button>
          <button
            type="button"
            className={`tab-btn ${activeTab === 'leave' ? 'tab-btn-active' : ''}`}
            onClick={() => setActiveTab('leave')}
          >
            Leave & Emergency
          </button>
          <button
            type="button"
            className={`tab-btn ${activeTab === 'services' ? 'tab-btn-active' : ''}`}
            onClick={() => setActiveTab('services')}
          >
            Service Catalog
          </button>
        </div>

        {activeTab === 'single' && (
          <form onSubmit={handleCreateSingle} className="slot-form-grid">
            <div className="form-group">
              <label>Date</label>
              <input
                type="date"
                min={todayStr()}
                value={singleForm.slotDate}
                onChange={(e) => setSingleForm({ ...singleForm, slotDate: e.target.value })}
                required
              />
            </div>
            <div className="form-group">
              <label>Start Time</label>
              <input
                type="time"
                value={singleForm.startTime}
                onChange={(e) => setSingleForm({ ...singleForm, startTime: e.target.value })}
                required
              />
            </div>
            <div className="form-group">
              <label>End Time</label>
              <input
                type="time"
                value={singleForm.endTime}
                onChange={(e) => setSingleForm({ ...singleForm, endTime: e.target.value })}
                required
              />
            </div>
            <div className="form-group">
              <label>Max Capacity</label>
              <input
                type="number"
                min="1"
                max="50"
                value={singleForm.maxCapacity}
                onChange={(e) => setSingleForm({ ...singleForm, maxCapacity: e.target.value })}
                required
              />
            </div>
            <div className="form-group" style={{ justifyContent: 'flex-end' }}>
              <button type="submit" className="btn btn-primary" disabled={submitting}>
                <Plus size={16} />
                Add Slot
              </button>
            </div>
          </form>
        )}

        {activeTab === 'bulk' && (
          <div>
            <div className="preset-pills" style={{ marginBottom: '14px' }}>
              <span className="text-muted" style={{ fontSize: '0.82rem', fontWeight: 600 }}>
                Quick Presets:
              </span>
              <button
                type="button"
                className="pill-btn"
                onClick={() =>
                  setBulkForm((f) => ({
                    ...f,
                    rangeStartTime: '09:00',
                    rangeEndTime: '13:00',
                    slotDurationMinutes: 30,
                  }))
                }
              >
                Morning 09:00–13:00
              </button>
              <button
                type="button"
                className="pill-btn"
                onClick={() =>
                  setBulkForm((f) => ({
                    ...f,
                    rangeStartTime: '14:00',
                    rangeEndTime: '18:00',
                    slotDurationMinutes: 30,
                  }))
                }
              >
                Afternoon 14:00–18:00
              </button>
              <button
                type="button"
                className="pill-btn"
                onClick={() =>
                  setBulkForm((f) => ({
                    ...f,
                    rangeStartTime: '09:00',
                    rangeEndTime: '17:00',
                    slotDurationMinutes: 30,
                  }))
                }
              >
                Full Day 09:00–17:00
              </button>
            </div>
            <form onSubmit={handleGenerateBulk} className="slot-form-grid">
              <div className="form-group">
                <label>Date</label>
                <input
                  type="date"
                  min={todayStr()}
                  value={bulkForm.slotDate}
                  onChange={(e) => setBulkForm({ ...bulkForm, slotDate: e.target.value })}
                  required
                />
              </div>
              <div className="form-group">
                <label>From</label>
                <input
                  type="time"
                  value={bulkForm.rangeStartTime}
                  onChange={(e) => setBulkForm({ ...bulkForm, rangeStartTime: e.target.value })}
                  required
                />
              </div>
              <div className="form-group">
                <label>To</label>
                <input
                  type="time"
                  value={bulkForm.rangeEndTime}
                  onChange={(e) => setBulkForm({ ...bulkForm, rangeEndTime: e.target.value })}
                  required
                />
              </div>
              <div className="form-group">
                <label>Slot Mins</label>
                <input
                  type="number"
                  min="5"
                  max="180"
                  value={bulkForm.slotDurationMinutes}
                  onChange={(e) =>
                    setBulkForm({ ...bulkForm, slotDurationMinutes: e.target.value })
                  }
                  required
                />
              </div>
              <div className="form-group">
                <label>Capacity</label>
                <input
                  type="number"
                  min="1"
                  max="50"
                  value={bulkForm.maxCapacity}
                  onChange={(e) => setBulkForm({ ...bulkForm, maxCapacity: e.target.value })}
                  required
                />
              </div>
              <div className="form-group" style={{ justifyContent: 'flex-end' }}>
                <button type="submit" className="btn btn-primary" disabled={submitting}>
                  <Sparkles size={16} />
                  Generate Slots
                </button>
              </div>
            </form>
          </div>
        )}

        {activeTab === 'schedule' && (
          <div className="form-stack">
            <form onSubmit={handleSaveSchedule} className="form-stack">
              <div className="form-group">
                <label>Weekly Working Days</label>
                <div className="filter-pills" style={{ marginTop: '4px' }}>
                  {ALL_WEEKDAYS.map((day) => {
                    const active = scheduleForm.workingDays.includes(day);
                    return (
                      <button
                        key={day}
                        type="button"
                        className={`pill-btn ${active ? 'pill-btn-active' : ''}`}
                        onClick={() => toggleWorkingDay(day)}
                      >
                        {day.slice(0, 3)}
                      </button>
                    );
                  })}
                </div>
              </div>

              <div className="slot-form-grid">
                <div className="form-group">
                  <label>Work Start</label>
                  <input
                    type="time"
                    value={scheduleForm.workStartTime}
                    onChange={(e) =>
                      setScheduleForm({ ...scheduleForm, workStartTime: e.target.value })
                    }
                    required
                  />
                </div>
                <div className="form-group">
                  <label>Work End</label>
                  <input
                    type="time"
                    value={scheduleForm.workEndTime}
                    onChange={(e) =>
                      setScheduleForm({ ...scheduleForm, workEndTime: e.target.value })
                    }
                    required
                  />
                </div>
                <div className="form-group">
                  <label>Default Duration (mins)</label>
                  <input
                    type="number"
                    min="5"
                    max="180"
                    value={scheduleForm.avgServiceMinutes}
                    onChange={(e) =>
                      setScheduleForm({ ...scheduleForm, avgServiceMinutes: e.target.value })
                    }
                    required
                  />
                </div>
                <div className="form-group">
                  <label>Daily Booking Limit</label>
                  <input
                    type="number"
                    min="1"
                    max="500"
                    value={scheduleForm.maxDailyAppointments}
                    onChange={(e) =>
                      setScheduleForm({ ...scheduleForm, maxDailyAppointments: e.target.value })
                    }
                    required
                  />
                </div>
                <div className="form-group" style={{ justifyContent: 'flex-end' }}>
                  <button type="submit" className="btn btn-primary" disabled={submitting}>
                    <Save size={15} /> Save Rules
                  </button>
                </div>
              </div>
            </form>

            <hr style={{ border: 'none', borderTop: '1px solid var(--border-color)' }} />

            <form onSubmit={handleAutoGenerateRange} className="slot-form-grid">
              <div className="form-group">
                <label>Auto-Generate From</label>
                <input
                  type="date"
                  min={todayStr()}
                  value={rangeForm.startDate}
                  onChange={(e) => setRangeForm({ ...rangeForm, startDate: e.target.value })}
                  required
                />
              </div>
              <div className="form-group">
                <label>To Date</label>
                <input
                  type="date"
                  min={rangeForm.startDate}
                  value={rangeForm.endDate}
                  onChange={(e) => setRangeForm({ ...rangeForm, endDate: e.target.value })}
                  required
                />
              </div>
              <div className="form-group">
                <label>Slot Mins</label>
                <input
                  type="number"
                  min="5"
                  max="180"
                  value={rangeForm.slotDurationMinutes}
                  onChange={(e) =>
                    setRangeForm({ ...rangeForm, slotDurationMinutes: e.target.value })
                  }
                  required
                />
              </div>
              <div className="form-group">
                <label>Capacity / Slot</label>
                <input
                  type="number"
                  min="1"
                  max="50"
                  value={rangeForm.maxCapacity}
                  onChange={(e) => setRangeForm({ ...rangeForm, maxCapacity: e.target.value })}
                  required
                />
              </div>
              <div className="form-group" style={{ justifyContent: 'flex-end' }}>
                <button type="submit" className="btn btn-success" disabled={submitting}>
                  <Sparkles size={15} /> Auto-Generate Range
                </button>
              </div>
            </form>

            <div className="edoc-split-grid" style={{ marginTop: '8px' }}>
              <div className="card" style={{ padding: '16px' }}>
                <h4 style={{ display: 'flex', alignItems: 'center', gap: '6px', marginBottom: '10px' }}>
                  <Coffee size={15} /> Breaks & Lunch Hours
                </h4>
                <form onSubmit={handleAddBreak} className="form-stack" style={{ marginBottom: '12px' }}>
                  <div className="form-group">
                    <input
                      type="text"
                      placeholder="Break Label (e.g. Lunch Break)"
                      value={breakForm.label}
                      onChange={(e) => setBreakForm({ ...breakForm, label: e.target.value })}
                      required
                    />
                  </div>
                  <div className="form-row-2">
                    <input
                      type="time"
                      value={breakForm.startTime}
                      onChange={(e) => setBreakForm({ ...breakForm, startTime: e.target.value })}
                      required
                    />
                    <input
                      type="time"
                      value={breakForm.endTime}
                      onChange={(e) => setBreakForm({ ...breakForm, endTime: e.target.value })}
                      required
                    />
                  </div>
                  <button type="submit" className="btn btn-outline btn-sm">
                    <Plus size={14} /> Add Break
                  </button>
                </form>

                {(profile?.breaks || []).length === 0 ? (
                  <p className="text-muted" style={{ fontSize: '0.82rem' }}>No breaks configured.</p>
                ) : (
                  <div className="notif-list">
                    {profile.breaks.map((br) => (
                      <div key={br.id} className="notif-item" style={{ padding: '8px 10px' }}>
                        <span>
                          <strong>{br.label}</strong> ({br.startTime?.slice(0, 5)} –{' '}
                          {br.endTime?.slice(0, 5)})
                        </span>
                        <button
                          type="button"
                          className="btn btn-danger-outline btn-sm"
                          onClick={() => handleDeleteBreak(br.id)}
                        >
                          <Trash2 size={13} />
                        </button>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              <div className="card" style={{ padding: '16px' }}>
                <h4 style={{ display: 'flex', alignItems: 'center', gap: '6px', marginBottom: '10px' }}>
                  <CalendarOff size={15} /> Holidays & Blocked Dates
                </h4>
                <form onSubmit={handleAddHoliday} className="form-stack" style={{ marginBottom: '12px' }}>
                  <input
                    type="date"
                    min={todayStr()}
                    value={holidayForm.holidayDate}
                    onChange={(e) => setHolidayForm({ ...holidayForm, holidayDate: e.target.value })}
                    required
                  />
                  <input
                    type="text"
                    placeholder="Reason (e.g. Public Holiday)"
                    value={holidayForm.reason}
                    onChange={(e) => setHolidayForm({ ...holidayForm, reason: e.target.value })}
                  />
                  <button type="submit" className="btn btn-outline btn-sm">
                    <Plus size={14} /> Mark Holiday
                  </button>
                </form>

                {(profile?.holidays || []).length === 0 ? (
                  <p className="text-muted" style={{ fontSize: '0.82rem' }}>No holidays marked.</p>
                ) : (
                  <div className="notif-list">
                    {profile.holidays.map((h) => (
                      <div key={h.id} className="notif-item" style={{ padding: '8px 10px' }}>
                        <span>
                          <strong>{h.holidayDate}</strong> — {h.reason}
                        </span>
                        <button
                          type="button"
                          className="btn btn-danger-outline btn-sm"
                          onClick={() => handleDeleteHoliday(h.id)}
                        >
                          <Trash2 size={13} />
                        </button>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </div>
          </div>
        )}

        {activeTab === 'leave' && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
            <div
              style={{
                display: 'grid',
                gridTemplateColumns: 'repeat(auto-fit, minmax(300px, 1fr))',
                gap: '18px',
              }}
            >
              <form
                onSubmit={handleApplyLeave}
                style={{
                  background: 'var(--bg-muted)',
                  border: '1px solid var(--border-color)',
                  borderRadius: '12px',
                  padding: '16px',
                }}
              >
                <h4 style={{ fontSize: '0.96rem', fontWeight: 700, marginBottom: '6px' }}>
                  Apply Planned Leave or Emergency Unavailability
                </h4>
                <p className="text-muted" style={{ fontSize: '0.82rem', marginBottom: '14px' }}>
                  Blocks new bookings during this period and notifies affected customers with
                  rescheduling & alternative provider suggestions instead of cancelling silently.
                </p>

                <div className="form-group">
                  <label>Leave Category</label>
                  <select
                    value={leaveForm.leaveType}
                    onChange={(e) => setLeaveForm({ ...leaveForm, leaveType: e.target.value })}
                  >
                    <option value="PLANNED_LEAVE">Planned Leave</option>
                    <option value="EMERGENCY">Emergency Unavailability</option>
                  </select>
                </div>

                <div className="grid-2">
                  <div className="form-group">
                    <label>Start Date</label>
                    <input
                      type="date"
                      value={leaveForm.startDate}
                      min={todayStr()}
                      onChange={(e) => setLeaveForm({ ...leaveForm, startDate: e.target.value })}
                      required
                    />
                  </div>
                  <div className="form-group">
                    <label>End Date</label>
                    <input
                      type="date"
                      value={leaveForm.endDate}
                      min={leaveForm.startDate || todayStr()}
                      onChange={(e) => setLeaveForm({ ...leaveForm, endDate: e.target.value })}
                      required
                    />
                  </div>
                </div>

                <div className="grid-2">
                  <div className="form-group">
                    <label>From Time (Optional partial day)</label>
                    <input
                      type="time"
                      value={leaveForm.startTime}
                      onChange={(e) => setLeaveForm({ ...leaveForm, startTime: e.target.value })}
                    />
                  </div>
                  <div className="form-group">
                    <label>To Time (Optional partial day)</label>
                    <input
                      type="time"
                      value={leaveForm.endTime}
                      onChange={(e) => setLeaveForm({ ...leaveForm, endTime: e.target.value })}
                    />
                  </div>
                </div>

                <div className="form-group">
                  <label>Reason / Patient Notice</label>
                  <input
                    type="text"
                    placeholder="e.g. Medical conference or urgent emergency duty"
                    value={leaveForm.reason}
                    onChange={(e) => setLeaveForm({ ...leaveForm, reason: e.target.value })}
                  />
                </div>

                <button type="submit" className="btn btn-primary" disabled={submitting} style={{ marginTop: '8px' }}>
                  {submitting ? 'Submitting...' : 'Save Leave & Notify Affected Patients'}
                </button>
              </form>

              <div>
                <h4 style={{ fontSize: '0.96rem', fontWeight: 700, marginBottom: '12px' }}>
                  Active Leaves & Impacted Appointments ({leaves.length})
                </h4>
                {!leaves.length ? (
                  <div className="empty-state" style={{ padding: '28px 16px' }}>
                    <p className="text-muted">No active planned leaves or emergency blocks recorded.</p>
                  </div>
                ) : (
                  <div style={{ display: 'flex', flexDirection: 'column', gap: '12px' }}>
                    {leaves.map((lv) => (
                      <div
                        key={lv.id}
                        style={{
                          padding: '14px',
                          background: lv.leaveType === 'EMERGENCY' ? 'var(--danger-soft)' : 'var(--warning-soft)',
                          border: '1px solid var(--border-color)',
                          borderRadius: '10px',
                        }}
                      >
                        <div
                          style={{
                            display: 'flex',
                            justifyContent: 'space-between',
                            alignItems: 'flex-start',
                            gap: '10px',
                          }}
                        >
                          <div>
                            <div style={{ display: 'flex', alignItems: 'center', gap: '8px', flexWrap: 'wrap' }}>
                              <span
                                className={`badge ${
                                  lv.leaveType === 'EMERGENCY' ? 'badge-cancelled' : 'badge-waiting'
                                }`}
                              >
                                {lv.leaveType === 'EMERGENCY' ? 'Emergency' : 'Planned Leave'}
                              </span>
                              <strong style={{ fontSize: '0.9rem' }}>
                                {lv.startDate} to {lv.endDate}
                              </strong>
                            </div>
                            <div className="text-muted" style={{ fontSize: '0.82rem', marginTop: '4px' }}>
                              {lv.startTime && lv.endTime
                                ? `Window: ${lv.startTime.slice(0, 5)} - ${lv.endTime.slice(0, 5)}`
                                : 'Full day(s) unavailable'}
                              {lv.reason ? ` • ${lv.reason}` : ''}
                            </div>
                          </div>
                          {lv.active && (
                            <button
                              type="button"
                              className="btn btn-outline btn-sm"
                              onClick={() => handleCancelLeave(lv.id)}
                            >
                              Cancel Leave
                            </button>
                          )}
                        </div>

                        <div style={{ marginTop: '10px', fontSize: '0.82rem' }}>
                          <strong>Affected Active Appointments: {lv.affectedAppointmentsCount || 0}</strong>
                          {lv.affectedAppointments?.length > 0 && (
                            <div
                              style={{
                                marginTop: '6px',
                                display: 'flex',
                                flexDirection: 'column',
                                gap: '4px',
                              }}
                            >
                              {lv.affectedAppointments.map((appt) => (
                                <div
                                  key={appt.id}
                                  style={{
                                    background: 'var(--bg-surface)',
                                    borderRadius: '6px',
                                    padding: '6px 10px',
                                    display: 'flex',
                                    justifyContent: 'space-between',
                                    alignItems: 'center',
                                    border: '1px solid var(--border-color)',
                                  }}
                                >
                                  <span>
                                    <strong>{appt.bookingReference}</strong> — {appt.customerName}
                                  </span>
                                  <span className="text-muted">
                                    {appt.slotDate} ({appt.startTime?.slice(0, 5)}) • {appt.status}
                                  </span>
                                </div>
                              ))}
                            </div>
                          )}
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </div>
          </div>
        )}

        {activeTab === 'services' && (
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(300px, 1fr))', gap: '20px' }}>
            <form onSubmit={handleAddService} className="form-stack card" style={{ padding: '18px' }}>
              <h3 className="edoc-panel-title" style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
                <Tag size={16} /> Add Consultation / Service Option
              </h3>
              <p className="text-muted" style={{ fontSize: '0.82rem' }}>
                Offer distinct appointment types with tailored durations and prices.
              </p>
              <div className="form-group">
                <label>Service Name</label>
                <input
                  type="text"
                  value={serviceForm.name}
                  onChange={(e) => setServiceForm({ ...serviceForm, name: e.target.value })}
                  placeholder="e.g. Full Checkup, Quick Follow-Up"
                  required
                />
              </div>
              <div className="form-group">
                <label>Description (Optional)</label>
                <input
                  type="text"
                  value={serviceForm.description}
                  onChange={(e) => setServiceForm({ ...serviceForm, description: e.target.value })}
                  placeholder="Includes vitals, review & care plan"
                />
              </div>
              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '10px' }}>
                <div className="form-group">
                  <label>Duration (mins)</label>
                  <input
                    type="number"
                    min={5}
                    max={240}
                    value={serviceForm.durationMinutes}
                    onChange={(e) => setServiceForm({ ...serviceForm, durationMinutes: e.target.value })}
                    required
                  />
                </div>
                <div className="form-group">
                  <label>Fee (INR)</label>
                  <input
                    type="number"
                    min={0}
                    step="10"
                    value={serviceForm.price}
                    onChange={(e) => setServiceForm({ ...serviceForm, price: e.target.value })}
                    required
                  />
                </div>
              </div>
              <button type="submit" className="btn btn-primary btn-sm">
                <Plus size={14} /> Add Service
              </button>
            </form>

            <div className="card" style={{ padding: '18px' }}>
              <h3 className="edoc-panel-title" style={{ marginBottom: '10px' }}>
                Your Service Catalog ({services.length})
              </h3>
              {services.length === 0 ? (
                <p className="text-muted">No custom services added yet. Customers currently use your default consultation fee.</p>
              ) : (
                <div className="notif-list">
                  {services.map((svc) => (
                    <div key={svc.id} className="notif-item">
                      <div>
                        <strong>{svc.name}</strong>{' '}
                        <span className={`badge ${svc.isActive ? 'badge-success' : 'badge-warning'}`}>
                          {svc.isActive ? 'Active' : 'Inactive'}
                        </span>
                        <div className="text-muted" style={{ fontSize: '0.82rem', marginTop: '3px' }}>
                          {svc.durationMinutes} mins • INR {svc.price}
                          {svc.description ? ` — ${svc.description}` : ''}
                        </div>
                      </div>
                      <button
                        type="button"
                        className="btn btn-outline btn-sm"
                        onClick={() => handleToggleService(svc)}
                      >
                        {svc.isActive ? 'Disable' : 'Enable'}
                      </button>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        )}
      </div>

      {/* Provider Calendar Overview */}
      {profile && (
        <div className="card" style={{ marginTop: '20px' }}>
          <AvailabilityCalendar
            year={calYear}
            month={calMonth}
            days={calDays}
            selectedDate={filterDate}
            onSelectDate={(day) => {
              setFilterDate(day.date);
              loadAll(day.date);
            }}
            onMonthChange={(y, m) => {
              setCalYear(y);
              setCalMonth(m);
              loadCalendar(profile.id, y, m);
            }}
          />
        </div>
      )}

      <div className="card" style={{ marginTop: '20px' }}>
        <div className="table-header-bar">
          <h3>
            Published Slots ({slots.length}) {filterDate ? `• ${filterDate}` : ''}
          </h3>
          <div style={{ display: 'flex', gap: '8px', alignItems: 'center' }}>
            <input
              type="date"
              value={filterDate}
              onChange={(e) => {
                setFilterDate(e.target.value);
                loadAll(e.target.value);
              }}
              className="compact-input"
            />
            {filterDate && (
              <button
                type="button"
                className="btn btn-outline"
                onClick={() => {
                  setFilterDate('');
                  loadAll('');
                }}
              >
                Show All
              </button>
            )}
          </div>
        </div>

        {loading ? (
          <p className="text-muted" style={{ marginTop: '12px' }}>Loading slots...</p>
        ) : slots.length === 0 ? (
          <div style={{ marginTop: '16px' }}>
            <EmptyState
              icon={Calendar}
              title="No slots published yet"
              description="Use Single Slot, Bulk Generator, or Auto-Generate Schedule Range above."
            />
          </div>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Date</th>
                  <th>Time Window</th>
                  <th>Booked / Cap</th>
                  <th>Status</th>
                  <th style={{ textAlign: 'right' }}>Actions</th>
                </tr>
              </thead>
              <tbody>
                {slots.map((slot) => (
                  <tr key={slot.id}>
                    <td>{slot.slotDate}</td>
                    <td>
                      <strong>
                        {slot.startTime?.slice(0, 5)} – {slot.endTime?.slice(0, 5)}
                      </strong>
                    </td>
                    <td>
                      {slot.bookedCount} / {slot.maxCapacity}
                    </td>
                    <td>
                      <StatusBadge status={slot.status} />
                    </td>
                    <td style={{ textAlign: 'right' }}>
                      <div className="action-group">
                        <button
                          type="button"
                          className="btn btn-outline btn-sm"
                          onClick={() => handleToggleBlock(slot)}
                        >
                          {slot.status === 'BLOCKED' ? (
                            <>
                              <Unlock size={14} /> Unblock
                            </>
                          ) : (
                            <>
                              <Lock size={14} /> Block
                            </>
                          )}
                        </button>
                        {slot.bookedCount === 0 && (
                          <button
                            type="button"
                            className="btn btn-danger-outline btn-sm"
                            onClick={() => handleDelete(slot.id)}
                          >
                            <Trash2 size={14} /> Delete
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {appointments.length > 0 && (
        <div className="card" style={{ marginTop: '20px' }}>
          <h3 className="edoc-panel-title">
            Scheduled Appointments ({appointments.length}) {filterDate ? `• ${filterDate}` : ''}
          </h3>
          <div className="table-wrap" style={{ marginTop: '10px' }}>
            <table className="data-table edoc-table">
              <thead>
                <tr>
                  <th>Token</th>
                  <th>Customer</th>
                  <th>Date & Time</th>
                  <th>Booking Ref</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {appointments.slice(0, 12).map((a) => (
                  <tr key={a.id}>
                    <td>
                      <span className="token-chip">
                        {a.tokenCode || `A${String(a.tokenNumber).padStart(3, '0')}`}
                      </span>
                    </td>
                    <td>{a.customerName}</td>
                    <td>
                      {a.slotDate} ({a.startTime?.slice(0, 5)})
                    </td>
                    <td>
                      <span className="ref-chip">{a.bookingReference}</span>
                    </td>
                    <td>
                      <StatusBadge status={a.status} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </DashboardLayout>
  );
}
