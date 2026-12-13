import { useEffect, useState } from 'react';
import {
  BarChart3,
  Clock,
  Download,
  FileSearch,
  RefreshCw,
  AlertCircle,
  CheckCircle2,
  ListChecks,
  Trash2,
  Users,
  BriefcaseMedical,
  Building2,
  Activity,
  ShieldAlert,
  Star,
  Siren,
  Eye,
  EyeOff,
  CreditCard,
  Award,
  Plus,
  Tag,
} from 'lucide-react';
import DashboardLayout from '../../components/DashboardLayout';
import StatusBadge from '../../components/StatusBadge';
import { adminNavItems } from '../../components/navConfig';
import {
  cancelAdminWaitlistApi,
  deleteAdminReviewApi,
  getAdminNoShowAnalyticsApi,
  getAdminPriorityQueueApi,
  getAdminProvidersApi,
  getAdminReviewsApi,
  getAdminWaitlistApi,
  getAdvancedAnalyticsApi,
  getAuditLogsApi,
  moderateAdminReviewApi,
  updateAdminNoShowPolicyApi,
  updateAdminUserRestrictionApi,
} from '../../api/adminApi';
import {
  assignProviderToBranchApi,
  createBranchApi,
  deleteBranchApi,
  getBranchesApi,
  updateBranchApi,
} from '../../api/branchApi';
import { getAdminPaymentsApi, refundPaymentApi } from '../../api/paymentApi';
import { getAdminLoyaltyApi, updateLoyaltyRulesApi } from '../../api/loyaltyApi';
import {
  createAdminCouponApi,
  getAdminCouponsApi,
  toggleAdminCouponStatusApi,
} from '../../api/couponApi';

const todayStr = () => new Date().toISOString().split('T')[0];
const minusDaysStr = (days) => {
  const d = new Date();
  d.setDate(d.getDate() - days);
  return d.toISOString().split('T')[0];
};

export default function AdminInsightsPage() {
  const [tab, setTab] = useState('analytics');
  const [providers, setProviders] = useState([]);
  const [analytics, setAnalytics] = useState(null);
  const [waitlist, setWaitlist] = useState([]);
  const [auditLogs, setAuditLogs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [success, setSuccess] = useState('');
  const [error, setError] = useState('');

  // Analytics filters
  const [startDate, setStartDate] = useState(minusDaysStr(29));
  const [endDate, setEndDate] = useState(todayStr());
  const [providerId, setProviderId] = useState('');

  // Waitlist filter
  const [waitlistStatus, setWaitlistStatus] = useState('');

  // Audit Log filters
  const [auditStartDate, setAuditStartDate] = useState(minusDaysStr(7));
  const [auditEndDate, setAuditEndDate] = useState(todayStr());
  const [auditActionType, setAuditActionType] = useState('');
  const [auditSearch, setAuditSearch] = useState('');

  // Phase 2 Admin states
  const [priorityQueue, setPriorityQueue] = useState([]);
  const [priorityDate, setPriorityDate] = useState(todayStr());
  const [noShowAnalytics, setNoShowAnalytics] = useState(null);
  const [policyForm, setPolicyForm] = useState({
    noShowRestrictionThreshold: 3,
    maxActiveBookingsWhenRestricted: 1,
    enforceActiveBookingCap: true,
    fullRefundHoursThreshold: 24,
    lateRefundPercent: 50,
  });
  const [reviews, setReviews] = useState([]);
  const [coupons, setCoupons] = useState([]);
  const [couponForm, setCouponForm] = useState({
    code: '',
    description: '',
    discountPercent: 15,
    maxDiscountAmount: 200,
    validUntil: '',
    usageLimit: '',
  });

  // Phase 4 Admin states (Branches, Payments, Loyalty)
  const [branches, setBranches] = useState([]);
  const [branchForm, setBranchForm] = useState({
    name: '',
    code: '',
    address: '',
    city: '',
    phone: '',
    email: '',
    openingTime: '08:30',
    closingTime: '20:00',
  });
  const [assignMap, setAssignMap] = useState({});
  const [payments, setPayments] = useState([]);
  const [loyaltyOverview, setLoyaltyOverview] = useState(null);
  const [loyaltyForm, setLoyaltyForm] = useState({
    pointsOnCompleted: 20,
    pointsOnFeedback: 5,
    pointsOnReferral: 25,
    redemptionCostPoints: 50,
    redemptionRewardLabel: 'Priority Pass & INR 100 Consultation Credit',
  });

  const loadAnalytics = async (
    s = startDate,
    e = endDate,
    p = providerId
  ) => {
    setLoading(true);
    setError('');
    try {
      const [provRes, anaRes] = await Promise.all([
        getAdminProvidersApi(),
        getAdvancedAnalyticsApi({
          startDate: s || undefined,
          endDate: e || undefined,
          providerId: p || undefined,
        }),
      ]);
      setProviders(provRes.data || []);
      setAnalytics(anaRes.data);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load analytics');
    } finally {
      setLoading(false);
    }
  };

  const loadWaitlist = async (status = waitlistStatus) => {
    setLoading(true);
    setError('');
    try {
      const res = await getAdminWaitlistApi(status || undefined);
      setWaitlist(res.data || []);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load waitlist entries');
    } finally {
      setLoading(false);
    }
  };

  const loadAuditLogs = async (
    s = auditStartDate,
    e = auditEndDate,
    act = auditActionType,
    q = auditSearch
  ) => {
    setLoading(true);
    setError('');
    try {
      const res = await getAuditLogsApi({
        startDate: s || undefined,
        endDate: e || undefined,
        actionType: act || undefined,
        q: q || undefined,
      });
      setAuditLogs(res.data || []);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load audit logs');
    } finally {
      setLoading(false);
    }
  };

  const loadPriorityQueue = async (d = priorityDate) => {
    setLoading(true);
    setError('');
    try {
      const res = await getAdminPriorityQueueApi(d || undefined);
      setPriorityQueue(res.data || []);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load priority queue');
    } finally {
      setLoading(false);
    }
  };

  const loadNoShow = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await getAdminNoShowAnalyticsApi();
      setNoShowAnalytics(res.data);
      if (res.data) {
        setPolicyForm({
          noShowRestrictionThreshold: res.data.noShowRestrictionThreshold ?? 3,
          maxActiveBookingsWhenRestricted: res.data.maxActiveBookingsWhenRestricted ?? 1,
          enforceActiveBookingCap: Boolean(res.data.enforceActiveBookingCap),
        });
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load no-show analytics');
    } finally {
      setLoading(false);
    }
  };

  const loadReviews = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await getAdminReviewsApi();
      setReviews(res.data || []);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load reviews');
    } finally {
      setLoading(false);
    }
  };

  const loadBranches = async () => {
    setLoading(true);
    setError('');
    try {
      const [brRes, provRes] = await Promise.all([
        getBranchesApi({ activeOnly: false }),
        getAdminProvidersApi(),
      ]);
      setBranches(brRes.data || []);
      setProviders(provRes.data || []);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load branches');
    } finally {
      setLoading(false);
    }
  };

  const loadPayments = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await getAdminPaymentsApi();
      setPayments(res.data || []);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load payment transactions');
    } finally {
      setLoading(false);
    }
  };

  const loadLoyalty = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await getAdminLoyaltyApi();
      setLoyaltyOverview(res.data);
      if (res.data) {
        setLoyaltyForm({
          pointsOnCompleted: res.data.pointsOnCompleted ?? 20,
          pointsOnFeedback: res.data.pointsOnFeedback ?? 5,
          pointsOnReferral: res.data.pointsOnReferral ?? 25,
          redemptionCostPoints: res.data.redemptionCostPoints ?? 50,
          redemptionRewardLabel: res.data.redemptionRewardLabel || '',
        });
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load loyalty rules');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAnalytics();
  }, []);

  const handleTabChange = (nextTab) => {
    setTab(nextTab);
    setError('');
    setSuccess('');
    if (nextTab === 'analytics') loadAnalytics();
    if (nextTab === 'waitlist') loadWaitlist();
    if (nextTab === 'priority') loadPriorityQueue();
    if (nextTab === 'noshow') loadNoShow();
    if (nextTab === 'reviews') loadReviews();
    if (nextTab === 'branches') loadBranches();
    if (nextTab === 'payments') loadPayments();
    if (nextTab === 'loyalty') loadLoyalty();
    if (nextTab === 'coupons') loadCoupons();
    if (nextTab === 'audit') loadAuditLogs();
  };

  const loadCoupons = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await getAdminCouponsApi();
      setCoupons(res.data || []);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load promo coupons');
    } finally {
      setLoading(false);
    }
  };

  const handleCreateCoupon = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    try {
      await createAdminCouponApi({
        code: couponForm.code,
        description: couponForm.description,
        discountPercent: Number(couponForm.discountPercent),
        maxDiscountAmount: couponForm.maxDiscountAmount ? Number(couponForm.maxDiscountAmount) : null,
        validUntil: couponForm.validUntil || null,
        usageLimit: couponForm.usageLimit ? Number(couponForm.usageLimit) : null,
      });
      setCouponForm({
        code: '',
        description: '',
        discountPercent: 15,
        maxDiscountAmount: 200,
        validUntil: '',
        usageLimit: '',
      });
      setSuccess('Promo coupon created!');
      await loadCoupons();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to create promo coupon');
    }
  };

  const handleToggleCoupon = async (c) => {
    setError('');
    setSuccess('');
    try {
      await toggleAdminCouponStatusApi(c.id, !c.isActive);
      setSuccess(`Coupon ${c.code} ${c.isActive ? 'deactivated' : 'activated'}`);
      await loadCoupons();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to toggle coupon');
    }
  };

  const handleCreateBranch = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    try {
      await createBranchApi(branchForm);
      setSuccess(`Branch ${branchForm.name} created!`);
      setBranchForm({
        name: '',
        code: '',
        address: '',
        city: '',
        phone: '',
        email: '',
        openingTime: '08:30',
        closingTime: '20:00',
      });
      await loadBranches();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to create branch');
    }
  };

  const handleToggleBranchActive = async (b) => {
    setError('');
    setSuccess('');
    try {
      await updateBranchApi(b.id, {
        name: b.name,
        code: b.code,
        address: b.address,
        city: b.city,
        phone: b.phone,
        email: b.email,
        openingTime: b.openingTime,
        closingTime: b.closingTime,
        isActive: !b.isActive,
      });
      setSuccess(`Branch ${b.name} ${b.isActive ? 'deactivated' : 'activated'}`);
      await loadBranches();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to update branch');
    }
  };

  const handleDeleteBranch = async (b) => {
    if (!window.confirm(`Delete branch ${b.name}?`)) return;
    setError('');
    setSuccess('');
    try {
      await deleteBranchApi(b.id);
      setSuccess(`Branch ${b.name} deleted`);
      await loadBranches();
    } catch (err) {
      setError(err.response?.data?.message || 'Cannot delete branch while providers are assigned');
    }
  };

  const handleAssignProvider = async (branchId) => {
    const provId = assignMap[branchId];
    if (!provId) return;
    setError('');
    setSuccess('');
    try {
      await assignProviderToBranchApi(branchId, Number(provId));
      setSuccess('Provider assigned to branch');
      await loadBranches();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to assign provider');
    }
  };

  const handleRefundPayment = async (tx) => {
    const reason = window.prompt(`Refund reason for ${tx.receiptNumber}:`, 'Cancelled appointment refund') ?? '';
    setError('');
    setSuccess('');
    try {
      await refundPaymentApi(tx.id, reason);
      setSuccess(`Refund recorded for ${tx.receiptNumber}`);
      await loadPayments();
    } catch (err) {
      setError(err.response?.data?.message || 'Could not process refund');
    }
  };

  const handleSaveLoyaltyRules = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    try {
      const res = await updateLoyaltyRulesApi({
        pointsOnCompleted: Number(loyaltyForm.pointsOnCompleted),
        pointsOnFeedback: Number(loyaltyForm.pointsOnFeedback),
        pointsOnReferral: Number(loyaltyForm.pointsOnReferral),
        redemptionCostPoints: Number(loyaltyForm.redemptionCostPoints),
        redemptionRewardLabel: loyaltyForm.redemptionRewardLabel,
      });
      setLoyaltyOverview(res.data);
      setSuccess('Loyalty reward rules updated!');
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to save loyalty rules');
    }
  };

  const handleSavePolicy = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    try {
      const res = await updateAdminNoShowPolicyApi({
        noShowRestrictionThreshold: Number(policyForm.noShowRestrictionThreshold),
        maxActiveBookingsWhenRestricted: Number(policyForm.maxActiveBookingsWhenRestricted),
        enforceActiveBookingCap: Boolean(policyForm.enforceActiveBookingCap),
        fullRefundHoursThreshold: Number(policyForm.fullRefundHoursThreshold),
        lateRefundPercent: Number(policyForm.lateRefundPercent),
      });
      setNoShowAnalytics(res.data);
      setSuccess('No-show & cancellation refund policy updated');
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to save policy');
    }
  };

  const handleToggleRiskRestriction = async (riskRow) => {
    const nextRestricted = !riskRow.bookingRestricted;
    let reason = '';
    if (nextRestricted) {
      reason =
        window.prompt(
          `Reason for restricting ${riskRow.fullName}:`,
          'Repeated missed appointments'
        ) ?? 'Repeated missed appointments';
    }
    setError('');
    setSuccess('');
    try {
      await updateAdminUserRestrictionApi(riskRow.userId, nextRestricted, reason);
      setSuccess(
        nextRestricted
          ? `Booking cap applied to ${riskRow.email}`
          : `Restriction cleared for ${riskRow.email}`
      );
      await loadNoShow();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to update user restriction');
    }
  };

  const handleModerateReview = async (rev) => {
    const nextVisible = rev.visible === false;
    const note = !nextVisible
      ? window.prompt('Moderation note (optional):', 'Hidden by administrator') ?? ''
      : '';
    setError('');
    setSuccess('');
    try {
      await moderateAdminReviewApi(rev.id, nextVisible, note);
      setSuccess(nextVisible ? 'Review restored to public listing' : 'Review hidden from public view');
      await loadReviews();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to moderate review');
    }
  };

  const handleDeleteReview = async (id) => {
    if (!window.confirm('Permanently delete this review?')) return;
    setError('');
    setSuccess('');
    try {
      await deleteAdminReviewApi(id);
      setSuccess('Review permanently deleted');
      await loadReviews();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to delete review');
    }
  };

  const handleCancelWaitlist = async (id) => {
    if (!window.confirm('Cancel this waitlist entry?')) return;
    setError('');
    setSuccess('');
    try {
      await cancelAdminWaitlistApi(id);
      setSuccess('Waitlist entry cancelled and slot offer cleared');
      await loadWaitlist();
    } catch (err) {
      setError(err.response?.data?.message || 'Could not cancel waitlist entry');
    }
  };

  const handleExportAnalyticsCsv = () => {
    if (!analytics) return;
    const rows = [
      ['Metric', 'Value'],
      ['Total Registered Users', analytics.totalRegisteredUsers],
      ['Total Providers', analytics.totalProviders],
      ['Total Branches', analytics.totalBranches],
      ['Filtered Total Appointments', analytics.totalAppointments],
      ['Daily Bookings (Today)', analytics.dailyBookings],
      ['Weekly Bookings (7d)', analytics.weeklyBookings],
      ['Monthly Bookings (30d)', analytics.monthlyBookings],
      ['Completed Appointments', analytics.completedAppointments],
      ['Cancelled Appointments', analytics.cancelledAppointments],
      ['No-Show Appointments', analytics.noShowAppointments],
      ['Completion %', `${analytics.completionPercentage}%`],
      ['No-Show %', `${analytics.noShowPercentage}%`],
      ['Average Waiting Time (mins)', analytics.averageWaitingMinutes],
      [],
      ['Provider', 'Specialization', 'Total', 'Completed', 'Cancelled', 'No-Show', 'Completion %', 'Avg Rating'],
      ...(analytics.providerPerformance || []).map((p) => [
        `"${(p.providerName || '').replace(/"/g, '""')}"`,
        `"${(p.specialization || '').replace(/"/g, '""')}"`,
        p.totalAppointments,
        p.completedAppointments,
        p.cancelledAppointments,
        p.noShowAppointments,
        `${p.completionRate}%`,
        p.averageRating,
      ]),
    ];
    const csv = rows.map((r) => r.join(',')).join('\n');
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `team9-analytics-${startDate}-to-${endDate}.csv`;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(url);
  };

  const maxPeak = Math.max(1, ...(analytics?.peakBookingHours || []).map((h) => h.bookingCount || 0));
  const maxTrend = Math.max(1, ...(analytics?.dailyTrend || []).map((d) => d.totalBookings || 0));

  return (
    <DashboardLayout
      title="Analytics, Waitlist & Audit Logs"
      subtitle="Database-backed platform metrics, automatic waitlist oversight, and immutable security audit trail"
      navItems={adminNavItems}
    >
      <div className="card filter-bar">
        <div
          style={{
            display: 'flex',
            gap: '8px',
            flexWrap: 'wrap',
            width: '100%',
          }}
        >
          <button
            type="button"
            className={`btn btn-sm ${tab === 'analytics' ? 'btn-primary' : 'btn-outline'}`}
            onClick={() => handleTabChange('analytics')}
          >
            <BarChart3 size={14} /> Advanced Analytics
          </button>
          <button
            type="button"
            className={`btn btn-sm ${tab === 'waitlist' ? 'btn-primary' : 'btn-outline'}`}
            onClick={() => handleTabChange('waitlist')}
          >
            <ListChecks size={14} /> Waitlist Queue
          </button>
          <button
            type="button"
            className={`btn btn-sm ${tab === 'priority' ? 'btn-primary' : 'btn-outline'}`}
            onClick={() => handleTabChange('priority')}
          >
            <Siren size={14} /> Priority Monitor
          </button>
          <button
            type="button"
            className={`btn btn-sm ${tab === 'noshow' ? 'btn-primary' : 'btn-outline'}`}
            onClick={() => handleTabChange('noshow')}
          >
            <ShieldAlert size={14} /> No-Show Risk & Policy
          </button>
          <button
            type="button"
            className={`btn btn-sm ${tab === 'reviews' ? 'btn-primary' : 'btn-outline'}`}
            onClick={() => handleTabChange('reviews')}
          >
            <Star size={14} /> Reviews Moderation
          </button>
          <button
            type="button"
            className={`btn btn-sm ${tab === 'branches' ? 'btn-primary' : 'btn-outline'}`}
            onClick={() => handleTabChange('branches')}
          >
            <Building2 size={14} /> Branches
          </button>
          <button
            type="button"
            className={`btn btn-sm ${tab === 'payments' ? 'btn-primary' : 'btn-outline'}`}
            onClick={() => handleTabChange('payments')}
          >
            <CreditCard size={14} /> Payments & Revenue
          </button>
          <button
            type="button"
            className={`btn btn-sm ${tab === 'loyalty' ? 'btn-primary' : 'btn-outline'}`}
            onClick={() => handleTabChange('loyalty')}
          >
            <Award size={14} /> Loyalty Rules
          </button>
          <button
            type="button"
            className={`btn btn-sm ${tab === 'coupons' ? 'btn-primary' : 'btn-outline'}`}
            onClick={() => handleTabChange('coupons')}
          >
            <Tag size={14} /> Promo Coupons
          </button>
          <button
            type="button"
            className={`btn btn-sm ${tab === 'audit' ? 'btn-primary' : 'btn-outline'}`}
            onClick={() => handleTabChange('audit')}
          >
            <FileSearch size={14} /> Audit Logs
          </button>
        </div>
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

      {tab === 'analytics' && (
        <>
          <div className="card filter-bar" style={{ marginTop: '18px' }}>
            <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap', alignItems: 'center' }}>
              <label style={{ fontSize: '0.84rem', fontWeight: 600 }}>From:</label>
              <input
                type="date"
                className="compact-input"
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
              />
              <label style={{ fontSize: '0.84rem', fontWeight: 600 }}>To:</label>
              <input
                type="date"
                className="compact-input"
                value={endDate}
                onChange={(e) => setEndDate(e.target.value)}
              />
              <select
                className="compact-input"
                value={providerId}
                onChange={(e) => setProviderId(e.target.value)}
              >
                <option value="">All Providers</option>
                {providers.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.fullName} ({p.specialization})
                  </option>
                ))}
              </select>
              <button
                type="button"
                className="btn btn-primary btn-sm"
                onClick={() => loadAnalytics(startDate, endDate, providerId)}
              >
                <RefreshCw size={14} /> Apply Filters
              </button>
            </div>

            <button type="button" className="btn btn-outline btn-sm" onClick={handleExportAnalyticsCsv}>
              <Download size={14} /> Export CSV Report
            </button>
          </div>

          {analytics && (
            <>
              <div className="edoc-stats-grid" style={{ marginTop: '18px' }}>
                <div className="card edoc-kpi-card">
                  <div>
                    <div className="edoc-kpi-num">{analytics.totalRegisteredUsers}</div>
                    <div className="edoc-kpi-label">Registered Users</div>
                  </div>
                  <div className="edoc-kpi-icon"><Users size={20} /></div>
                </div>
                <div className="card edoc-kpi-card">
                  <div>
                    <div className="edoc-kpi-num">{analytics.totalProviders}</div>
                    <div className="edoc-kpi-label">Providers</div>
                  </div>
                  <div className="edoc-kpi-icon"><BriefcaseMedical size={20} /></div>
                </div>
                <div className="card edoc-kpi-card">
                  <div>
                    <div className="edoc-kpi-num">{analytics.totalBranches}</div>
                    <div className="edoc-kpi-label">Active Branches</div>
                  </div>
                  <div className="edoc-kpi-icon"><Building2 size={20} /></div>
                </div>
                <div className="card edoc-kpi-card">
                  <div>
                    <div className="edoc-kpi-num">INR {analytics.totalRevenue ?? 0}</div>
                    <div className="edoc-kpi-label">
                      Verified Revenue ({analytics.successfulPaymentsCount ?? 0} tx)
                    </div>
                  </div>
                  <div className="edoc-kpi-icon"><CreditCard size={20} /></div>
                </div>
                <div className="card edoc-kpi-card">
                  <div>
                    <div className="edoc-kpi-num">{analytics.totalAppointments}</div>
                    <div className="edoc-kpi-label">Range Appointments</div>
                  </div>
                  <div className="edoc-kpi-icon"><Activity size={20} /></div>
                </div>
              </div>

              <div className="queue-metrics-grid" style={{ marginBottom: '20px' }}>
                <div className="card mini-stat">
                  <span className="mini-label">Daily / Weekly / Monthly</span>
                  <strong className="mini-value">
                    {analytics.dailyBookings} / {analytics.weeklyBookings} / {analytics.monthlyBookings}
                  </strong>
                </div>
                <div className="card mini-stat">
                  <span className="mini-label">Completion Rate</span>
                  <strong className="mini-value text-success">{analytics.completionPercentage}%</strong>
                  <small className="text-muted">{analytics.completedAppointments} completed</small>
                </div>
                <div className="card mini-stat">
                  <span className="mini-label">No-Show Rate</span>
                  <strong className="mini-value" style={{ color: 'var(--danger)' }}>
                    {analytics.noShowPercentage}%
                  </strong>
                  <small className="text-muted">
                    {analytics.noShowAppointments} no-show • {analytics.cancelledAppointments} cancelled
                  </small>
                </div>
                <div className="card mini-stat">
                  <span className="mini-label">Avg Waiting Time</span>
                  <strong className="mini-value">
                    <Clock size={14} style={{ verticalAlign: 'middle', marginRight: '4px' }} />
                    {analytics.averageWaitingMinutes} mins
                  </strong>
                </div>
              </div>

              <div className="edoc-split-grid">
                <div className="card">
                  <h3 className="edoc-panel-title">Daily Booking Trend</h3>
                  <p className="edoc-panel-sub">Total vs Completed visits in selected window</p>
                  <div className="analytics-chart-grid" style={{ marginTop: '14px' }}>
                    {(analytics.dailyTrend || []).map((day) => {
                      const totalPct = Math.round(((day.totalBookings || 0) / maxTrend) * 100);
                      const compPct = Math.round(((day.completedCount || 0) / maxTrend) * 100);
                      return (
                        <div key={day.date} className="chart-col">
                          <div className="chart-bars">
                            <div
                              className="chart-bar-total"
                              style={{ height: `${Math.max(6, totalPct)}%` }}
                              title={`Total: ${day.totalBookings}`}
                            />
                            <div
                              className="chart-bar-done"
                              style={{ height: `${Math.max(6, compPct)}%` }}
                              title={`Completed: ${day.completedCount}`}
                            />
                          </div>
                          <strong style={{ fontSize: '0.8rem' }}>{day.totalBookings}</strong>
                          <span className="text-muted" style={{ fontSize: '0.72rem' }}>
                            {String(day.date).slice(5)}
                          </span>
                        </div>
                      );
                    })}
                  </div>
                </div>

                <div className="card">
                  <h3 className="edoc-panel-title">Peak Booking Hours</h3>
                  <p className="edoc-panel-sub">Busiest appointment hours by booking volume</p>
                  {(analytics.peakBookingHours || []).length === 0 ? (
                    <p className="text-muted" style={{ marginTop: '14px' }}>No bookings in this range.</p>
                  ) : (
                    <div className="form-stack" style={{ marginTop: '14px' }}>
                      {analytics.peakBookingHours.slice(0, 6).map((h) => {
                        const pct = Math.round((h.bookingCount / maxPeak) * 100);
                        return (
                          <div key={h.hour}>
                            <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.84rem', marginBottom: '4px' }}>
                              <strong>{h.hourLabel}</strong>
                              <span>{h.bookingCount} bookings</span>
                            </div>
                            <div style={{ height: '8px', background: 'var(--bg-muted)', borderRadius: '999px', overflow: 'hidden' }}>
                              <div style={{ width: `${Math.max(8, pct)}%`, height: '100%', background: 'var(--brand-primary)' }} />
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  )}
                </div>
              </div>

              <div className="card" style={{ marginTop: '20px' }}>
                <h3 className="edoc-panel-title">Provider Performance Breakdown</h3>
                <div className="table-wrap" style={{ marginTop: '12px' }}>
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>Provider</th>
                        <th>Specialization</th>
                        <th>Total</th>
                        <th>Completed</th>
                        <th>Cancelled</th>
                        <th>No-Show</th>
                        <th>Completion %</th>
                        <th>Effective Time</th>
                        <th>Rating</th>
                      </tr>
                    </thead>
                    <tbody>
                      {(analytics.providerPerformance || []).map((p) => (
                        <tr key={p.providerId}>
                          <td><strong>{p.providerName}</strong></td>
                          <td>{p.specialization}</td>
                          <td>{p.totalAppointments}</td>
                          <td>{p.completedAppointments}</td>
                          <td>{p.cancelledAppointments}</td>
                          <td>{p.noShowAppointments}</td>
                          <td><strong>{p.completionRate}%</strong></td>
                          <td>{p.avgServiceMinutes}m</td>
                          <td>{p.averageRating > 0 ? `${p.averageRating} ★` : 'New'}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            </>
          )}
        </>
      )}

      {tab === 'waitlist' && (
        <div className="card" style={{ marginTop: '18px' }}>
          <div className="table-header-bar">
            <div>
              <h3 className="edoc-panel-title">Platform Waitlist Management ({waitlist.length})</h3>
              <p className="edoc-panel-sub">
                Monitor customer waitlist positions, timed slot offers, and automatic reallocations
              </p>
            </div>
            <div style={{ display: 'flex', gap: '8px' }}>
              <select
                className="compact-input"
                value={waitlistStatus}
                onChange={(e) => {
                  setWaitlistStatus(e.target.value);
                  loadWaitlist(e.target.value);
                }}
              >
                <option value="">All Statuses</option>
                <option value="WAITING">WAITING</option>
                <option value="NOTIFIED">NOTIFIED (Active Offer)</option>
                <option value="BOOKED">BOOKED</option>
                <option value="EXPIRED">EXPIRED</option>
                <option value="CANCELLED">CANCELLED</option>
              </select>
              <button type="button" className="btn btn-outline btn-sm" onClick={() => loadWaitlist()}>
                <RefreshCw size={14} /> Refresh
              </button>
            </div>
          </div>

          {loading ? (
            <p className="text-muted" style={{ marginTop: '12px' }}>Loading waitlist...</p>
          ) : waitlist.length === 0 ? (
            <p className="text-muted" style={{ marginTop: '12px' }}>No waitlist entries found.</p>
          ) : (
            <div className="table-wrap" style={{ marginTop: '12px' }}>
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Pos</th>
                    <th>Customer</th>
                    <th>Provider</th>
                    <th>Date & Offered Slot</th>
                    <th>Offer Expiry</th>
                    <th>Status</th>
                    <th style={{ textAlign: 'right' }}>Action</th>
                  </tr>
                </thead>
                <tbody>
                  {waitlist.map((w) => (
                    <tr key={w.id}>
                      <td>{w.queuePosition ? <strong>#{w.queuePosition}</strong> : '-'}</td>
                      <td>
                        <strong>{w.customerName}</strong>
                        <div className="text-muted" style={{ fontSize: '0.78rem' }}>{w.customerEmail}</div>
                      </td>
                      <td>
                        <strong>{w.providerName}</strong>
                        <div className="text-muted" style={{ fontSize: '0.78rem' }}>{w.specialization}</div>
                      </td>
                      <td>
                        {w.desiredDate}
                        {(w.offeredStartTime || w.slotStartTime) && (
                          <div className="text-muted" style={{ fontSize: '0.78rem' }}>
                            {(w.offeredStartTime || w.slotStartTime).slice(0, 5)} –{' '}
                            {(w.offeredEndTime || w.slotEndTime)?.slice(0, 5)}
                          </div>
                        )}
                      </td>
                      <td>
                        {w.offerExpiresAt ? (
                          <span>
                            {new Date(w.offerExpiresAt).toLocaleTimeString()}
                            {w.offerRemainingSeconds != null && (
                              <div className="text-muted" style={{ fontSize: '0.76rem' }}>
                                {Math.ceil(w.offerRemainingSeconds / 60)}m left
                              </div>
                            )}
                          </span>
                        ) : (
                          <span className="text-muted">—</span>
                        )}
                      </td>
                      <td><StatusBadge status={w.status} /></td>
                      <td style={{ textAlign: 'right' }}>
                        {(w.status === 'WAITING' || w.status === 'NOTIFIED') && (
                          <button
                            type="button"
                            className="btn btn-danger-outline btn-sm"
                            onClick={() => handleCancelWaitlist(w.id)}
                          >
                            <Trash2 size={14} /> Cancel
                          </button>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {tab === 'audit' && (
        <div className="card" style={{ marginTop: '18px' }}>
          <div className="table-header-bar">
            <div>
              <h3 className="edoc-panel-title">Centralized Security & Activity Audit Logs</h3>
              <p className="edoc-panel-sub">
                Read-only chronological trail of bookings, logins, QR check-ins, leaves, and admin actions
              </p>
            </div>
          </div>

          <div className="filter-bar" style={{ marginTop: '14px', marginBottom: '16px' }}>
            <input
              type="date"
              className="compact-input"
              value={auditStartDate}
              onChange={(e) => setAuditStartDate(e.target.value)}
            />
            <input
              type="date"
              className="compact-input"
              value={auditEndDate}
              onChange={(e) => setAuditEndDate(e.target.value)}
            />
            <select
              className="compact-input"
              value={auditActionType}
              onChange={(e) => setAuditActionType(e.target.value)}
            >
              <option value="">All Activities</option>
              <option value="USER_REGISTERED">USER_REGISTERED</option>
              <option value="USER_LOGIN">USER_LOGIN</option>
              <option value="APPOINTMENT_BOOKED">APPOINTMENT_BOOKED</option>
              <option value="APPOINTMENT_CANCELLED">APPOINTMENT_CANCELLED</option>
              <option value="APPOINTMENT_RESCHEDULED">APPOINTMENT_RESCHEDULED</option>
              <option value="QR_CHECK_IN">QR_CHECK_IN</option>
              <option value="QUEUE_STATUS_CHANGED">QUEUE_STATUS_CHANGED</option>
              <option value="CALL_NEXT">CALL_NEXT</option>
              <option value="PROVIDER_AVAILABILITY_UPDATED">PROVIDER_AVAILABILITY_UPDATED</option>
              <option value="PROVIDER_LEAVE_CREATED">PROVIDER_LEAVE_CREATED</option>
              <option value="WAITLIST_OFFERED">WAITLIST_OFFERED</option>
              <option value="WAITLIST_ACCEPTED">WAITLIST_ACCEPTED</option>
              <option value="QUEUE_PRIORITY_UPDATED">QUEUE_PRIORITY_UPDATED</option>
              <option value="USER_RESTRICTION_UPDATED">USER_RESTRICTION_UPDATED</option>
              <option value="NO_SHOW_POLICY_UPDATED">NO_SHOW_POLICY_UPDATED</option>
              <option value="REVIEW_SUBMITTED">REVIEW_SUBMITTED</option>
              <option value="REVIEW_MODERATED">REVIEW_MODERATED</option>
              <option value="REVIEW_DELETED">REVIEW_DELETED</option>
              <option value="ADMIN_USER_STATUS_UPDATED">ADMIN_USER_STATUS_UPDATED</option>
            </select>
            <input
              type="text"
              className="compact-input"
              placeholder="Search actor email, ref, or details..."
              value={auditSearch}
              onChange={(e) => setAuditSearch(e.target.value)}
              style={{ flex: 1, minWidth: '200px' }}
            />
            <button
              type="button"
              className="btn btn-primary btn-sm"
              onClick={() => loadAuditLogs(auditStartDate, auditEndDate, auditActionType, auditSearch)}
            >
              Filter Logs
            </button>
          </div>

          {loading ? (
            <p className="text-muted">Loading audit logs...</p>
          ) : auditLogs.length === 0 ? (
            <p className="text-muted">No audit events match the selected filters.</p>
          ) : (
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Timestamp</th>
                    <th>Actor</th>
                    <th>Activity</th>
                    <th>Reference</th>
                    <th>Details</th>
                  </tr>
                </thead>
                <tbody>
                  {auditLogs.slice(0, 150).map((log) => (
                    <tr key={log.id}>
                      <td style={{ whiteSpace: 'nowrap', fontSize: '0.8rem' }}>
                        {log.createdAt ? new Date(log.createdAt).toLocaleString() : ''}
                      </td>
                      <td>
                        <strong>{log.actorEmail || 'SYSTEM'}</strong>
                        <div className="text-muted" style={{ fontSize: '0.74rem' }}>
                          {log.actorRole}
                        </div>
                      </td>
                      <td>
                        <span className="badge badge-brand">{log.actionType}</span>
                      </td>
                      <td>
                        {log.recordReference ? (
                          <span className="ref-chip">{log.recordReference}</span>
                        ) : (
                          '-'
                        )}
                      </td>
                      <td style={{ fontSize: '0.84rem' }}>{log.details}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {/* PRIORITY QUEUE MONITOR TAB */}
      {tab === 'priority' && (
        <div className="card" style={{ marginTop: '20px' }}>
          <div className="table-header-bar" style={{ marginBottom: '14px' }}>
            <div>
              <h3 className="edoc-panel-title">Emergency & Priority Queue Monitor</h3>
              <p className="edoc-panel-sub">
                Tracks active EMERGENCY and PRIORITY cases escalated by authorized providers
              </p>
            </div>
            <div style={{ display: 'flex', gap: '8px', alignItems: 'center' }}>
              <input
                type="date"
                className="compact-input"
                value={priorityDate}
                onChange={(e) => {
                  setPriorityDate(e.target.value);
                  loadPriorityQueue(e.target.value);
                }}
              />
              <button type="button" className="btn btn-outline btn-sm" onClick={() => loadPriorityQueue()}>
                <RefreshCw size={14} /> Refresh
              </button>
            </div>
          </div>

          {loading ? (
            <p className="text-muted">Loading priority appointments...</p>
          ) : priorityQueue.length === 0 ? (
            <p className="text-muted">No PRIORITY or EMERGENCY queue cases active for {priorityDate}.</p>
          ) : (
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Token</th>
                    <th>Priority</th>
                    <th>Customer</th>
                    <th>Provider</th>
                    <th>Time</th>
                    <th>Status</th>
                    <th>Escalation Note</th>
                  </tr>
                </thead>
                <tbody>
                  {priorityQueue.map((item) => (
                    <tr key={item.id}>
                      <td>
                        <span className="token-chip">{item.tokenCode}</span>
                      </td>
                      <td>
                        <span
                          className={`badge ${
                            item.queuePriority === 'EMERGENCY' ? 'badge-danger' : 'badge-warning'
                          }`}
                        >
                          {item.queuePriority}
                        </span>
                      </td>
                      <td>
                        <strong>{item.customerName}</strong>
                        <div className="text-muted" style={{ fontSize: '0.78rem' }}>
                          {item.bookingReference}
                        </div>
                      </td>
                      <td>
                        {item.providerName}
                        <div className="text-muted" style={{ fontSize: '0.78rem' }}>
                          {item.specialization}
                        </div>
                      </td>
                      <td>
                        {item.slotDate} ({item.startTime?.slice(0, 5)})
                      </td>
                      <td>
                        <StatusBadge status={item.status} />
                      </td>
                      <td style={{ fontSize: '0.84rem' }}>{item.priorityNote || '-'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {/* NO-SHOW RISK & POLICY TAB */}
      {tab === 'noshow' && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '18px', marginTop: '20px' }}>
          {noShowAnalytics && (
            <div className="edoc-stats-grid">
              <div className="card edoc-kpi-card">
                <div>
                  <div className="edoc-kpi-num">{noShowAnalytics.totalNoShows}</div>
                  <div className="edoc-kpi-label">Total No-Shows ({noShowAnalytics.overallNoShowRate}%)</div>
                </div>
              </div>
              <div className="card edoc-kpi-card">
                <div>
                  <div className="edoc-kpi-num">{noShowAnalytics.highRiskCustomerCount}</div>
                  <div className="edoc-kpi-label">High-Risk Customers</div>
                </div>
              </div>
              <div className="card edoc-kpi-card">
                <div>
                  <div className="edoc-kpi-num">{noShowAnalytics.mediumRiskCustomerCount}</div>
                  <div className="edoc-kpi-label">Medium-Risk Customers</div>
                </div>
              </div>
              <div className="card edoc-kpi-card">
                <div>
                  <div className="edoc-kpi-num">{noShowAnalytics.restrictedCustomerCount}</div>
                  <div className="edoc-kpi-label">Restricted Accounts</div>
                </div>
              </div>
            </div>
          )}

          <form className="card" onSubmit={handleSavePolicy}>
            <h3 className="edoc-panel-title" style={{ marginBottom: '6px' }}>
              Configurable No-Show Restriction Policy
            </h3>
            <p className="text-muted" style={{ fontSize: '0.82rem', marginBottom: '14px' }}>
              Risk predictions highlight patterns for review without auto-rejecting users. Booking caps apply only when confirmed NO_SHOW count meets the threshold or an admin restricts an account.
            </p>
            <div style={{ display: 'flex', gap: '14px', flexWrap: 'wrap', alignItems: 'flex-end' }}>
              <div className="form-group" style={{ marginBottom: 0 }}>
                <label style={{ fontSize: '0.8rem' }}>NO_SHOW Threshold</label>
                <input
                  type="number"
                  min={1}
                  max={20}
                  className="compact-input"
                  value={policyForm.noShowRestrictionThreshold}
                  onChange={(e) =>
                    setPolicyForm({ ...policyForm, noShowRestrictionThreshold: e.target.value })
                  }
                />
              </div>
              <div className="form-group" style={{ marginBottom: 0 }}>
                <label style={{ fontSize: '0.8rem' }}>Max Active Bookings When Restricted</label>
                <input
                  type="number"
                  min={0}
                  max={10}
                  className="compact-input"
                  value={policyForm.maxActiveBookingsWhenRestricted}
                  onChange={(e) =>
                    setPolicyForm({ ...policyForm, maxActiveBookingsWhenRestricted: e.target.value })
                  }
                />
              </div>
              <div className="form-group" style={{ marginBottom: 0 }}>
                <label style={{ fontSize: '0.8rem' }}>Full Refund Threshold (hrs)</label>
                <input
                  type="number"
                  min={0}
                  max={168}
                  className="compact-input"
                  value={policyForm.fullRefundHoursThreshold}
                  onChange={(e) =>
                    setPolicyForm({ ...policyForm, fullRefundHoursThreshold: e.target.value })
                  }
                />
              </div>
              <div className="form-group" style={{ marginBottom: 0 }}>
                <label style={{ fontSize: '0.8rem' }}>Late Cancel Refund (%)</label>
                <input
                  type="number"
                  min={0}
                  max={100}
                  className="compact-input"
                  value={policyForm.lateRefundPercent}
                  onChange={(e) =>
                    setPolicyForm({ ...policyForm, lateRefundPercent: e.target.value })
                  }
                />
              </div>
              <label className="checkbox-inline" style={{ marginBottom: '6px' }}>
                <input
                  type="checkbox"
                  checked={policyForm.enforceActiveBookingCap}
                  onChange={(e) =>
                    setPolicyForm({ ...policyForm, enforceActiveBookingCap: e.target.checked })
                  }
                />
                <span>Enforce threshold cap</span>
              </label>
              <button type="submit" className="btn btn-primary btn-sm">
                Save Policy
              </button>
            </div>
          </form>

          <div className="card">
            <h3 className="edoc-panel-title" style={{ marginBottom: '12px' }}>
              Customer No-Show Risk Profiles
            </h3>
            {loading ? (
              <p className="text-muted">Evaluating customer attendance profiles...</p>
            ) : !noShowAnalytics?.customerRisks?.length ? (
              <p className="text-muted">No customer attendance data available yet.</p>
            ) : (
              <div className="table-wrap">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>Customer</th>
                      <th>Score / Level</th>
                      <th>Completed / No-Show / Cancelled</th>
                      <th>Rule Breakdown</th>
                      <th>Restriction</th>
                      <th style={{ textAlign: 'right' }}>Action</th>
                    </tr>
                  </thead>
                  <tbody>
                    {noShowAnalytics.customerRisks.map((row) => (
                      <tr key={row.userId}>
                        <td>
                          <strong>{row.fullName}</strong>
                          <div className="text-muted" style={{ fontSize: '0.78rem' }}>
                            {row.email}
                          </div>
                        </td>
                        <td>
                          <span
                            className={`badge ${
                              row.riskLevel === 'HIGH'
                                ? 'badge-danger'
                                : row.riskLevel === 'MEDIUM'
                                  ? 'badge-warning'
                                  : 'badge-success'
                            }`}
                          >
                            {row.riskLevel} ({row.riskScore}/100)
                          </span>
                        </td>
                        <td style={{ fontSize: '0.84rem' }}>
                          {row.completedCount} ok / <strong>{row.noShowCount} no-show</strong> /{' '}
                          {row.cancelledCount} cancel ({row.noShowRatePercent}%)
                        </td>
                        <td style={{ fontSize: '0.78rem', maxWidth: '280px' }}>
                          {(row.riskFactors || []).join(' • ')}
                        </td>
                        <td>
                          <span className={`badge ${row.bookingRestricted ? 'badge-danger' : 'badge-brand'}`}>
                            {row.bookingRestricted ? 'Restricted' : 'Standard'}
                          </span>
                          {row.restrictionReason && (
                            <div className="text-muted" style={{ fontSize: '0.74rem' }}>
                              {row.restrictionReason}
                            </div>
                          )}
                        </td>
                        <td style={{ textAlign: 'right' }}>
                          <button
                            type="button"
                            className={`btn btn-sm ${
                              row.bookingRestricted ? 'btn-soft-primary' : 'btn-danger-outline'
                            }`}
                            onClick={() => handleToggleRiskRestriction(row)}
                          >
                            {row.bookingRestricted ? 'Clear Cap' : 'Restrict'}
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      )}

      {/* REVIEWS MODERATION TAB */}
      {tab === 'reviews' && (
        <div className="card" style={{ marginTop: '20px' }}>
          <div className="table-header-bar" style={{ marginBottom: '14px' }}>
            <div>
              <h3 className="edoc-panel-title">Customer Feedback & Review Moderation</h3>
              <p className="edoc-panel-sub">
                Hide inappropriate comments from provider profiles or permanently delete invalid reviews
              </p>
            </div>
            <button type="button" className="btn btn-outline btn-sm" onClick={loadReviews}>
              <RefreshCw size={14} /> Refresh
            </button>
          </div>

          {loading ? (
            <p className="text-muted">Loading reviews...</p>
          ) : reviews.length === 0 ? (
            <p className="text-muted">No customer feedback submitted yet.</p>
          ) : (
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Customer</th>
                    <th>Provider</th>
                    <th>Rating</th>
                    <th>Comment</th>
                    <th>Visibility</th>
                    <th style={{ textAlign: 'right' }}>Moderation</th>
                  </tr>
                </thead>
                <tbody>
                  {reviews.map((rev) => {
                    const isVisible = rev.visible !== false;
                    return (
                      <tr key={rev.id}>
                        <td>
                          <strong>{rev.customerName}</strong>
                          <div className="text-muted" style={{ fontSize: '0.76rem' }}>
                            {rev.bookingReference || `Appt #${rev.appointmentId}`}
                          </div>
                        </td>
                        <td>{rev.providerName || `Provider #${rev.providerId}`}</td>
                        <td>
                          <strong>{rev.rating} ★</strong>
                        </td>
                        <td style={{ maxWidth: '280px', fontSize: '0.84rem' }}>
                          {rev.comment || <span className="text-muted">(No written comment)</span>}
                          {rev.moderationNote && (
                            <div className="text-muted" style={{ fontSize: '0.74rem', marginTop: '3px' }}>
                              Note: {rev.moderationNote}
                            </div>
                          )}
                        </td>
                        <td>
                          <span className={`badge ${isVisible ? 'badge-success' : 'badge-warning'}`}>
                            {isVisible ? 'Visible' : 'Hidden'}
                          </span>
                        </td>
                        <td style={{ textAlign: 'right' }}>
                          <div className="action-group" style={{ justifyContent: 'flex-end' }}>
                            <button
                              type="button"
                              className="btn btn-outline btn-sm"
                              onClick={() => handleModerateReview(rev)}
                            >
                              {isVisible ? <EyeOff size={13} /> : <Eye size={13} />}{' '}
                              {isVisible ? 'Hide' : 'Restore'}
                            </button>
                            <button
                              type="button"
                              className="btn btn-danger-outline btn-sm"
                              onClick={() => handleDeleteReview(rev.id)}
                            >
                              <Trash2 size={13} />
                            </button>
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {/* MULTI-BRANCH MANAGEMENT TAB */}
      {tab === 'branches' && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '18px', marginTop: '20px' }}>
          <form className="card" onSubmit={handleCreateBranch}>
            <h3 className="edoc-panel-title" style={{ marginBottom: '12px' }}>
              Create Service Branch
            </h3>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: '10px' }}>
              <input
                type="text"
                className="compact-input"
                placeholder="Branch Name (e.g. Downtown Clinic)"
                value={branchForm.name}
                onChange={(e) => setBranchForm({ ...branchForm, name: e.target.value })}
                required
              />
              <input
                type="text"
                className="compact-input"
                placeholder="Code (e.g. BR-DTN)"
                value={branchForm.code}
                onChange={(e) => setBranchForm({ ...branchForm, code: e.target.value })}
                required
              />
              <input
                type="text"
                className="compact-input"
                placeholder="City (e.g. Bengaluru)"
                value={branchForm.city}
                onChange={(e) => setBranchForm({ ...branchForm, city: e.target.value })}
                required
              />
              <input
                type="text"
                className="compact-input"
                placeholder="Address"
                value={branchForm.address}
                onChange={(e) => setBranchForm({ ...branchForm, address: e.target.value })}
                required
              />
              <input
                type="time"
                className="compact-input"
                value={branchForm.openingTime}
                onChange={(e) => setBranchForm({ ...branchForm, openingTime: e.target.value })}
              />
              <input
                type="time"
                className="compact-input"
                value={branchForm.closingTime}
                onChange={(e) => setBranchForm({ ...branchForm, closingTime: e.target.value })}
              />
              <button type="submit" className="btn btn-primary btn-sm">
                <Plus size={14} /> Add Branch
              </button>
            </div>
          </form>

          <div className="card">
            <h3 className="edoc-panel-title" style={{ marginBottom: '12px' }}>
              All Branches & Provider Assignment ({branches.length})
            </h3>
            {loading ? (
              <p className="text-muted">Loading branches...</p>
            ) : !branches.length ? (
              <p className="text-muted">No branches configured yet.</p>
            ) : (
              <div className="table-wrap">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>Branch / Code</th>
                      <th>City & Hours</th>
                      <th>Stats</th>
                      <th>Assign Provider</th>
                      <th>Status</th>
                      <th style={{ textAlign: 'right' }}>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {branches.map((b) => (
                      <tr key={b.id}>
                        <td>
                          <strong>{b.name}</strong>
                          <div className="text-muted" style={{ fontSize: '0.78rem' }}>
                            {b.code} • {b.address}
                          </div>
                        </td>
                        <td style={{ fontSize: '0.84rem' }}>
                          {b.city}
                          <div className="text-muted" style={{ fontSize: '0.76rem' }}>
                            {b.openingTime?.slice(0, 5)} – {b.closingTime?.slice(0, 5)}
                          </div>
                        </td>
                        <td style={{ fontSize: '0.82rem' }}>
                          {b.providerCount} providers • {b.todayAppointmentsCount} today •{' '}
                          <strong>{b.activeQueueCount}</strong> active
                        </td>
                        <td>
                          <div style={{ display: 'flex', gap: '6px', alignItems: 'center' }}>
                            <select
                              className="compact-input"
                              style={{ fontSize: '0.78rem' }}
                              value={assignMap[b.id] || ''}
                              onChange={(e) =>
                                setAssignMap((prev) => ({ ...prev, [b.id]: e.target.value }))
                              }
                            >
                              <option value="">-- Pick provider --</option>
                              {providers.map((p) => (
                                <option key={p.id} value={p.id}>
                                  {p.fullName}
                                </option>
                              ))}
                            </select>
                            <button
                              type="button"
                              className="btn btn-soft-primary btn-sm"
                              onClick={() => handleAssignProvider(b.id)}
                            >
                              Assign
                            </button>
                          </div>
                        </td>
                        <td>
                          <span className={`badge ${b.isActive ? 'badge-success' : 'badge-danger'}`}>
                            {b.isActive ? 'Active' : 'Inactive'}
                          </span>
                        </td>
                        <td style={{ textAlign: 'right' }}>
                          <div className="action-group" style={{ justifyContent: 'flex-end' }}>
                            <button
                              type="button"
                              className="btn btn-outline btn-sm"
                              onClick={() => handleToggleBranchActive(b)}
                            >
                              {b.isActive ? 'Disable' : 'Activate'}
                            </button>
                            <button
                              type="button"
                              className="btn btn-danger-outline btn-sm"
                              onClick={() => handleDeleteBranch(b)}
                            >
                              <Trash2 size={13} />
                            </button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      )}

      {/* PAYMENTS & REVENUE TAB */}
      {tab === 'payments' && (
        <div className="card" style={{ marginTop: '20px' }}>
          <div className="table-header-bar" style={{ marginBottom: '12px' }}>
            <div>
              <h3 className="edoc-panel-title">Digital Payments & Revenue</h3>
              <p className="edoc-panel-sub">
                Verified Razorpay test-mode transactions and refund management
              </p>
            </div>
            <button type="button" className="btn btn-outline btn-sm" onClick={loadPayments}>
              <RefreshCw size={14} /> Refresh
            </button>
          </div>
          {loading ? (
            <p className="text-muted">Loading payments...</p>
          ) : !payments.length ? (
            <p className="text-muted">No digital payment transactions recorded yet.</p>
          ) : (
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Receipt</th>
                    <th>Customer</th>
                    <th>Provider / Branch</th>
                    <th>Amount</th>
                    <th>Status</th>
                    <th style={{ textAlign: 'right' }}>Refund</th>
                  </tr>
                </thead>
                <tbody>
                  {payments.map((tx) => (
                    <tr key={tx.id}>
                      <td>
                        <span className="ref-chip">{tx.receiptNumber}</span>
                        <div className="text-muted" style={{ fontSize: '0.74rem' }}>
                          {tx.razorpayPaymentId || tx.razorpayOrderId}
                        </div>
                      </td>
                      <td>
                        <strong>{tx.customerName}</strong>
                        <div className="text-muted" style={{ fontSize: '0.76rem' }}>
                          {tx.bookingReference}
                        </div>
                      </td>
                      <td>
                        {tx.providerName}
                        <div className="text-muted" style={{ fontSize: '0.76rem' }}>
                          {tx.branchName || '-'}
                        </div>
                      </td>
                      <td>
                        <strong>INR {tx.amount}</strong>
                      </td>
                      <td>
                        <StatusBadge status={tx.status} />
                      </td>
                      <td style={{ textAlign: 'right' }}>
                        {tx.status === 'SUCCESS' ? (
                          <button
                            type="button"
                            className="btn btn-danger-outline btn-sm"
                            onClick={() => handleRefundPayment(tx)}
                          >
                            Mark Refunded
                          </button>
                        ) : (
                          <span className="text-muted" style={{ fontSize: '0.78rem' }}>
                            {tx.refundReference || '-'}
                          </span>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {/* LOYALTY RULES TAB */}
      {tab === 'loyalty' && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '18px', marginTop: '20px' }}>
          <form className="card" onSubmit={handleSaveLoyaltyRules}>
            <h3 className="edoc-panel-title" style={{ marginBottom: '12px' }}>
              Configurable Loyalty & Reward Rules
            </h3>
            <div style={{ display: 'flex', gap: '12px', flexWrap: 'wrap', alignItems: 'flex-end' }}>
              <div className="form-group" style={{ marginBottom: 0 }}>
                <label style={{ fontSize: '0.78rem' }}>Completed Visit Pts</label>
                <input
                  type="number"
                  className="compact-input"
                  value={loyaltyForm.pointsOnCompleted}
                  onChange={(e) =>
                    setLoyaltyForm({ ...loyaltyForm, pointsOnCompleted: e.target.value })
                  }
                />
              </div>
              <div className="form-group" style={{ marginBottom: 0 }}>
                <label style={{ fontSize: '0.78rem' }}>Feedback Pts</label>
                <input
                  type="number"
                  className="compact-input"
                  value={loyaltyForm.pointsOnFeedback}
                  onChange={(e) =>
                    setLoyaltyForm({ ...loyaltyForm, pointsOnFeedback: e.target.value })
                  }
                />
              </div>
              <div className="form-group" style={{ marginBottom: 0 }}>
                <label style={{ fontSize: '0.78rem' }}>Referral Pts</label>
                <input
                  type="number"
                  className="compact-input"
                  value={loyaltyForm.pointsOnReferral}
                  onChange={(e) =>
                    setLoyaltyForm({ ...loyaltyForm, pointsOnReferral: e.target.value })
                  }
                />
              </div>
              <div className="form-group" style={{ marginBottom: 0 }}>
                <label style={{ fontSize: '0.78rem' }}>Redeem Cost (Pts)</label>
                <input
                  type="number"
                  className="compact-input"
                  value={loyaltyForm.redemptionCostPoints}
                  onChange={(e) =>
                    setLoyaltyForm({ ...loyaltyForm, redemptionCostPoints: e.target.value })
                  }
                />
              </div>
              <div className="form-group" style={{ marginBottom: 0, flex: 1, minWidth: '200px' }}>
                <label style={{ fontSize: '0.78rem' }}>Reward Label</label>
                <input
                  type="text"
                  className="compact-input"
                  value={loyaltyForm.redemptionRewardLabel}
                  onChange={(e) =>
                    setLoyaltyForm({ ...loyaltyForm, redemptionRewardLabel: e.target.value })
                  }
                />
              </div>
              <button type="submit" className="btn btn-primary btn-sm">
                Save Rules
              </button>
            </div>
          </form>

          <div className="card">
            <h3 className="edoc-panel-title" style={{ marginBottom: '12px' }}>
              Platform Loyalty Transactions ({loyaltyOverview?.transactions?.length || 0})
            </h3>
            {!loyaltyOverview?.transactions?.length ? (
              <p className="text-muted">No loyalty point transactions recorded yet.</p>
            ) : (
              <div className="table-wrap">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>Customer</th>
                      <th>Action</th>
                      <th>Points</th>
                      <th>Description</th>
                    </tr>
                  </thead>
                  <tbody>
                    {loyaltyOverview.transactions.slice(0, 80).map((t) => (
                      <tr key={t.id}>
                        <td>
                          <strong>{t.userName}</strong>
                          <div className="text-muted" style={{ fontSize: '0.76rem' }}>
                            {t.userEmail}
                          </div>
                        </td>
                        <td>
                          <span className="badge badge-brand">{t.actionType}</span>
                        </td>
                        <td>
                          <strong>{t.points >= 0 ? `+${t.points}` : t.points}</strong>
                        </td>
                        <td style={{ fontSize: '0.84rem' }}>{t.description}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      )}

      {tab === 'coupons' && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '18px', marginTop: '20px' }}>
          <form className="card" onSubmit={handleCreateCoupon}>
            <h3 className="edoc-panel-title" style={{ marginBottom: '12px' }}>
              Create Promo / Discount Coupon
            </h3>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: '12px' }}>
              <div className="form-group">
                <label>Coupon Code</label>
                <input
                  type="text"
                  value={couponForm.code}
                  onChange={(e) => setCouponForm({ ...couponForm, code: e.target.value.toUpperCase() })}
                  placeholder="WELCOME20"
                  required
                />
              </div>
              <div className="form-group">
                <label>Discount (%)</label>
                <input
                  type="number"
                  min={1}
                  max={90}
                  value={couponForm.discountPercent}
                  onChange={(e) => setCouponForm({ ...couponForm, discountPercent: e.target.value })}
                  required
                />
              </div>
              <div className="form-group">
                <label>Max Discount (INR)</label>
                <input
                  type="number"
                  min={0}
                  value={couponForm.maxDiscountAmount}
                  onChange={(e) => setCouponForm({ ...couponForm, maxDiscountAmount: e.target.value })}
                />
              </div>
              <div className="form-group">
                <label>Valid Until (Optional)</label>
                <input
                  type="date"
                  value={couponForm.validUntil}
                  onChange={(e) => setCouponForm({ ...couponForm, validUntil: e.target.value })}
                />
              </div>
              <div className="form-group">
                <label>Usage Limit (Optional)</label>
                <input
                  type="number"
                  min={1}
                  value={couponForm.usageLimit}
                  onChange={(e) => setCouponForm({ ...couponForm, usageLimit: e.target.value })}
                  placeholder="Unlimited"
                />
              </div>
              <div className="form-group">
                <label>Description</label>
                <input
                  type="text"
                  value={couponForm.description}
                  onChange={(e) => setCouponForm({ ...couponForm, description: e.target.value })}
                  placeholder="First visit discount"
                />
              </div>
            </div>
            <button type="submit" className="btn btn-primary btn-sm" style={{ marginTop: '8px' }}>
              <Plus size={14} /> Create Coupon
            </button>
          </form>

          <div className="card">
            <h3 className="edoc-panel-title" style={{ marginBottom: '12px' }}>
              All Promo Coupons ({coupons.length})
            </h3>
            {coupons.length === 0 ? (
              <p className="text-muted">No promo coupons created yet.</p>
            ) : (
              <div className="table-wrap">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>Code</th>
                      <th>Discount</th>
                      <th>Usage</th>
                      <th>Valid Until</th>
                      <th>Status</th>
                      <th style={{ textAlign: 'right' }}>Action</th>
                    </tr>
                  </thead>
                  <tbody>
                    {coupons.map((c) => (
                      <tr key={c.id}>
                        <td>
                          <strong>{c.code}</strong>
                          {c.description && <div className="text-muted" style={{ fontSize: '0.76rem' }}>{c.description}</div>}
                        </td>
                        <td>
                          {c.discountPercent}%{c.maxDiscountAmount ? ` (up to INR ${c.maxDiscountAmount})` : ''}
                        </td>
                        <td>
                          {c.usedCount} / {c.usageLimit ?? '∞'}
                        </td>
                        <td>{c.validUntil || 'No expiry'}</td>
                        <td>
                          <span className={`badge ${c.isActive ? 'badge-success' : 'badge-warning'}`}>
                            {c.isActive ? 'Active' : 'Inactive'}
                          </span>
                        </td>
                        <td style={{ textAlign: 'right' }}>
                          <button
                            type="button"
                            className="btn btn-outline btn-sm"
                            onClick={() => handleToggleCoupon(c)}
                          >
                            {c.isActive ? 'Deactivate' : 'Activate'}
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      )}
    </DashboardLayout>
  );
}
