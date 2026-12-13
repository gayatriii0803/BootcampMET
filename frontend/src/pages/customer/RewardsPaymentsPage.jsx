import { useEffect, useState } from 'react';
import {
  Award,
  CreditCard,
  Gift,
  Copy,
  CheckCircle2,
  AlertCircle,
  RefreshCw,
} from 'lucide-react';
import DashboardLayout from '../../components/DashboardLayout';
import StatusBadge from '../../components/StatusBadge';
import { customerNavItems } from '../../components/navConfig';
import { getMyLoyaltyApi, redeemLoyaltyApi } from '../../api/loyaltyApi';
import { getMyPaymentsApi } from '../../api/paymentApi';
import { downloadAppointmentReceiptPdfApi } from '../../api/appointmentApi';

export default function RewardsPaymentsPage() {
  const [loyalty, setLoyalty] = useState(null);
  const [payments, setPayments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [redeeming, setRedeeming] = useState(false);
  const [success, setSuccess] = useState('');
  const [error, setError] = useState('');

  const loadAll = async () => {
    setLoading(true);
    setError('');
    try {
      const [loyRes, payRes] = await Promise.all([
        getMyLoyaltyApi(),
        getMyPaymentsApi(),
      ]);
      setLoyalty(loyRes.data);
      setPayments(payRes.data || []);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load rewards and payments');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAll();
  }, []);

  const handleCopyReferral = async () => {
    if (!loyalty?.referralCode) return;
    try {
      await navigator.clipboard.writeText(loyalty.referralCode);
      setSuccess(`Copied referral code ${loyalty.referralCode}!`);
    } catch {
      setSuccess(`Your referral code is ${loyalty.referralCode}`);
    }
  };

  const handleRedeem = async () => {
    setRedeeming(true);
    setError('');
    setSuccess('');
    try {
      const res = await redeemLoyaltyApi();
      setLoyalty(res.data);
      setSuccess(`Reward redeemed: ${res.data.redemptionRewardLabel}`);
    } catch (err) {
      setError(err.response?.data?.message || 'Could not redeem loyalty points');
    } finally {
      setRedeeming(false);
    }
  };

  return (
    <DashboardLayout
      title="Rewards, Referrals & Payments"
      subtitle="Track loyalty points, share referral codes, redeem perks, and download verified payment receipts"
      navItems={customerNavItems}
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

      {loyalty && (
        <>
          <div className="edoc-stats-grid" style={{ marginBottom: '20px' }}>
            <div className="card edoc-kpi-card">
              <div>
                <div className="edoc-kpi-num">{loyalty.pointsBalance}</div>
                <div className="edoc-kpi-label">Available Points</div>
              </div>
              <div className="edoc-kpi-icon">
                <Award size={22} />
              </div>
            </div>

            <div className="card edoc-kpi-card">
              <div>
                <div className="edoc-kpi-num">{loyalty.referralCode}</div>
                <div className="edoc-kpi-label">Your Referral Code</div>
              </div>
              <button type="button" className="btn btn-soft-primary btn-sm" onClick={handleCopyReferral}>
                <Copy size={14} /> Copy
              </button>
            </div>

            <div className="card edoc-kpi-card">
              <div>
                <div className="edoc-kpi-num">+{loyalty.pointsOnCompleted} / +{loyalty.pointsOnFeedback}</div>
                <div className="edoc-kpi-label">Completed Visit / Review Bonus</div>
              </div>
              <div className="edoc-kpi-icon">
                <Gift size={22} />
              </div>
            </div>

            <div className="card edoc-kpi-card">
              <div>
                <div className="edoc-kpi-num">{loyalty.redemptionCostPoints} pts</div>
                <div className="edoc-kpi-label">{loyalty.redemptionRewardLabel}</div>
              </div>
              <button
                type="button"
                className="btn btn-primary btn-sm"
                disabled={!loyalty.eligibleToRedeem || redeeming}
                onClick={handleRedeem}
              >
                {redeeming ? 'Redeeming...' : 'Redeem'}
              </button>
            </div>
          </div>

          <div className="card" style={{ marginBottom: '20px' }}>
            <div className="table-header-bar" style={{ marginBottom: '12px' }}>
              <div>
                <h3 className="edoc-panel-title">Loyalty Points Ledger</h3>
                <p className="edoc-panel-sub">
                  Earn +{loyalty.pointsOnCompleted} pts per completed visit, +{loyalty.pointsOnFeedback} pts per review, and +{loyalty.pointsOnReferral} pts per referred user
                </p>
              </div>
              <button type="button" className="btn btn-outline btn-sm" onClick={loadAll}>
                <RefreshCw size={14} /> Refresh
              </button>
            </div>

            {!loyalty.transactions?.length ? (
              <p className="text-muted">No loyalty point transactions yet. Complete an appointment to earn points!</p>
            ) : (
              <div className="table-wrap">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>Date</th>
                      <th>Action</th>
                      <th>Points</th>
                      <th>Description</th>
                    </tr>
                  </thead>
                  <tbody>
                    {loyalty.transactions.map((tx) => (
                      <tr key={tx.id}>
                        <td style={{ fontSize: '0.8rem', whiteSpace: 'nowrap' }}>
                          {tx.createdAt ? new Date(tx.createdAt).toLocaleString() : ''}
                        </td>
                        <td>
                          <span className="badge badge-brand">{tx.actionType}</span>
                        </td>
                        <td>
                          <strong style={{ color: tx.points >= 0 ? '#15803d' : '#b91c1c' }}>
                            {tx.points >= 0 ? `+${tx.points}` : tx.points}
                          </strong>
                        </td>
                        <td style={{ fontSize: '0.84rem' }}>{tx.description}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </>
      )}

      <div className="card">
        <div className="table-header-bar" style={{ marginBottom: '12px' }}>
          <div>
            <h3 className="edoc-panel-title">
              <CreditCard size={16} style={{ verticalAlign: 'middle', marginRight: '6px' }} />
              Digital Payment Transactions & Receipts
            </h3>
            <p className="edoc-panel-sub">
              Razorpay test-mode orders, verified payments, refunds, and downloadable PDF receipts
            </p>
          </div>
        </div>

        {loading ? (
          <p className="text-muted">Loading payment transactions...</p>
        ) : payments.length === 0 ? (
          <p className="text-muted">
            No online payment transactions recorded yet. You can initiate payment directly from any booking in My Appointments.
          </p>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Receipt #</th>
                  <th>Booking</th>
                  <th>Provider / Branch</th>
                  <th>Amount</th>
                  <th>Status</th>
                  <th style={{ textAlign: 'right' }}>PDF Receipt</th>
                </tr>
              </thead>
              <tbody>
                {payments.map((tx) => (
                  <tr key={tx.id}>
                    <td>
                      <span className="ref-chip">{tx.receiptNumber}</span>
                    </td>
                    <td>
                      <strong>{tx.bookingReference}</strong>
                      <div className="text-muted" style={{ fontSize: '0.78rem' }}>
                        {tx.slotDate} ({tx.startTime?.slice(0, 5)})
                      </div>
                    </td>
                    <td>
                      {tx.providerName}
                      {tx.branchName && (
                        <div className="text-muted" style={{ fontSize: '0.76rem' }}>
                          {tx.branchName}
                        </div>
                      )}
                    </td>
                    <td>
                      <strong>INR {tx.amount}</strong>
                    </td>
                    <td>
                      <StatusBadge status={tx.status} />
                      {tx.failureReason && (
                        <div className="text-muted" style={{ fontSize: '0.74rem' }}>
                          {tx.failureReason}
                        </div>
                      )}
                    </td>
                    <td style={{ textAlign: 'right' }}>
                      <button
                        type="button"
                        className="btn btn-soft-primary btn-sm"
                        onClick={() => downloadAppointmentReceiptPdfApi(tx.appointmentId, tx.bookingReference)}
                      >
                        Download PDF
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </DashboardLayout>
  );
}
