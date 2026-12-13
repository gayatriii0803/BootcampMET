import { useEffect, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import {
  CalendarCheck2,
  ArrowLeft,
  AlertCircle,
  CheckCircle2,
  Eye,
  EyeOff,
  User,
  Stethoscope,
  ShieldCheck,
  QrCode,
  Clock,
  BellRing,
  Sparkles,
  KeyRound,
  Mail,
} from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { forgotPasswordApi, resetPasswordApi } from '../../api/authApi';
import { getBranchesApi } from '../../api/branchApi';

const INITIAL_FORM = {
  fullName: '',
  email: '',
  password: '',
  phone: '',
  role: 'CUSTOMER',
  specialization: '',
  departmentOrCategory: '',
  clinicOrLocation: '',
  branchId: '',
  referralCode: '',
  avgServiceMinutes: 15,
};

const PORTAL_META = {
  CUSTOMER: {
    label: 'Customer',
    icon: User,
    headline: 'Book slots without clashes & skip waiting rooms.',
    perks: ['QR Digital Token Pass', 'Live Queue Position & ETA', 'Smart Waiting List Alerts'],
  },
  PROVIDER: {
    label: 'Provider',
    icon: Stethoscope,
    headline: 'Run your schedule, check-ins & walk-ins effortlessly.',
    perks: ['Single & Bulk Slot Generator', '1-Click Queue & QR Ref Check-In', 'Walk-In Desk & Profile Controls'],
  },
  ADMIN: {
    label: 'Admin',
    icon: ShieldCheck,
    headline: 'Monitor every queue, provider, and booking in real time.',
    perks: ['7-Day Analytics Trend Chart', 'User & Provider Governance', 'CSV Export & Live Queue Monitor'],
  },
};

export default function LoginRegisterPage() {
  const [searchParams] = useSearchParams();
  const rawMode = searchParams.get('mode');
  const initialMode =
    rawMode === 'register' || rawMode === 'forgot' ? rawMode : 'login';
  const initialPortal = (searchParams.get('portal') || 'CUSTOMER').toUpperCase();

  const [mode, setMode] = useState(initialMode);
  const [loginPortal, setLoginPortal] = useState(
    PORTAL_META[initialPortal] ? initialPortal : 'CUSTOMER'
  );
  const [form, setForm] = useState({
    ...INITIAL_FORM,
    role: initialPortal === 'PROVIDER' ? 'PROVIDER' : 'CUSTOMER',
  });
  const [showPassword, setShowPassword] = useState(false);
  const [branches, setBranches] = useState([]);
  const [error, setError] = useState('');
  const [successMessage, setSuccessMessage] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [forgotStep, setForgotStep] = useState(1);
  const [forgotEmail, setForgotEmail] = useState('');
  const [otpCode, setOtpCode] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showResetPassword, setShowResetPassword] = useState(false);

  const { login, register, isAuthenticated, user, getDashboardPath } = useAuth();
  const navigate = useNavigate();

  useEffect(() => {
    getBranchesApi({ activeOnly: true })
      .then((res) => setBranches(res.data || []))
      .catch(() => setBranches([]));
  }, []);

  useEffect(() => {
    const paramMode = searchParams.get('mode');
    if (paramMode === 'register' || paramMode === 'login' || paramMode === 'forgot') {
      setMode(paramMode);
    }
    const paramPortal = searchParams.get('portal')?.toUpperCase();
    if (paramPortal && PORTAL_META[paramPortal]) {
      setLoginPortal(paramPortal);
      if (paramPortal === 'PROVIDER' || paramPortal === 'CUSTOMER') {
        setForm((prev) => ({ ...prev, role: paramPortal }));
      }
    }
  }, [searchParams]);

  useEffect(() => {
    if (isAuthenticated && user) {
      navigate(getDashboardPath(user.role), { replace: true });
    }
  }, [isAuthenticated, user, navigate, getDashboardPath]);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setForm((prev) => ({ ...prev, [name]: value }));
  };

  const extractApiError = (err, fallback) => {
    const validationData = err.response?.data?.data;
    if (validationData && typeof validationData === 'object') {
      const firstMsg = Object.values(validationData)[0];
      return firstMsg || err.response?.data?.message || fallback;
    }
    return err.response?.data?.message || fallback;
  };

  const openForgotMode = () => {
    setMode('forgot');
    setForgotStep(1);
    setForgotEmail(form.email || '');
    setOtpCode('');
    setNewPassword('');
    setConfirmPassword('');
    setError('');
    setSuccessMessage('');
    navigate('/auth?mode=forgot', { replace: true });
  };

  const backToLoginMode = (prefillEmail = '') => {
    setMode('login');
    setForgotStep(1);
    setOtpCode('');
    setNewPassword('');
    setConfirmPassword('');
    setError('');
    if (prefillEmail) {
      setForm((prev) => ({ ...prev, email: prefillEmail, password: '' }));
    }
    navigate('/auth?mode=login', { replace: true });
  };

  const handleForgotSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccessMessage('');

    if (forgotStep === 1) {
      setSubmitting(true);
      try {
        const res = await forgotPasswordApi(forgotEmail.trim());
        setSuccessMessage(
          res?.message ||
            'If an account exists for that email, a 6-digit password reset code has been sent.'
        );
        setForgotStep(2);
      } catch (err) {
        setError(extractApiError(err, 'Unable to send reset code. Please try again.'));
      } finally {
        setSubmitting(false);
      }
      return;
    }

    if (newPassword.length < 6) {
      setError('New password must be at least 6 characters.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setError('New password and confirmation do not match.');
      return;
    }

    setSubmitting(true);
    try {
      const res = await resetPasswordApi({
        email: forgotEmail.trim(),
        otpCode: otpCode.trim(),
        newPassword,
      });
      backToLoginMode(forgotEmail.trim());
      setSuccessMessage(
        res?.message || 'Password reset successful! Please sign in with your new password.'
      );
    } catch (err) {
      setError(extractApiError(err, 'Invalid or expired reset code. Please try again.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleResendResetCode = async () => {
    if (!forgotEmail.trim()) return;
    setError('');
    setSuccessMessage('');
    setSubmitting(true);
    try {
      const res = await forgotPasswordApi(forgotEmail.trim());
      setSuccessMessage(
        res?.message ||
          'If an account exists for that email, a fresh 6-digit reset code has been sent.'
      );
    } catch (err) {
      setError(extractApiError(err, 'Unable to resend reset code. Please try again.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccessMessage('');
    setSubmitting(true);

    try {
      if (mode === 'login') {
        const loggedInUser = await login({
          email: form.email,
          password: form.password,
        });
        navigate(getDashboardPath(loggedInUser.role), { replace: true });
      } else {
        const payload = {
          fullName: form.fullName,
          email: form.email,
          password: form.password,
          phone: form.phone,
          role: form.role,
          referralCode: form.referralCode?.trim() || undefined,
        };
        if (form.role === 'PROVIDER') {
          payload.specialization = form.specialization;
          payload.departmentOrCategory = form.departmentOrCategory;
          payload.clinicOrLocation = form.clinicOrLocation;
          payload.branchId = form.branchId ? Number(form.branchId) : undefined;
          payload.avgServiceMinutes = Number(form.avgServiceMinutes) || 15;
        }
        await register(payload);
        setForm(INITIAL_FORM);
        setMode('login');
        setSuccessMessage('Registration Successful! Please log in to continue.');
        navigate('/auth?mode=login', { replace: true });
      }
    } catch (err) {
      setError(extractApiError(err, 'Authentication failed. Please try again.'));
    } finally {
      setSubmitting(false);
    }
  };

  const activeMeta =
    mode === 'register'
      ? PORTAL_META[form.role === 'PROVIDER' ? 'PROVIDER' : 'CUSTOMER']
      : PORTAL_META[loginPortal];

  return (
    <div className="auth-split-shell">
      {/* Left Showcase Panel */}
      <aside className="auth-showcase">
        <div className="auth-showcase-top">
          <Link to="/" className="auth-brand-pill">
            <CalendarCheck2 size={18} />
            <span>QUEUEFLOW • SMART BOOKING</span>
          </Link>

          <h1 className="auth-showcase-title">{activeMeta.headline}</h1>
          <p className="auth-showcase-sub">
            Production-ready appointment scheduling, clash-free slot locks, QR check-in, and
            automated Email & SMS notifications.
          </p>

          <div className="auth-perk-list">
            {activeMeta.perks.map((perk) => (
              <div key={perk} className="auth-perk-item">
                <CheckCircle2 size={17} />
                <span>{perk}</span>
              </div>
            ))}
          </div>
        </div>

        <div className="auth-showcase-cards">
          <div className="auth-glass-card">
            <QrCode size={20} />
            <div>
              <strong>QR Digital Pass</strong>
              <span>Instant check-in & .ics calendar sync</span>
            </div>
          </div>
          <div className="auth-glass-card">
            <Clock size={20} />
            <div>
              <strong>Live Queue TV</strong>
              <span>Auto-refreshing waiting room display</span>
            </div>
          </div>
          <div className="auth-glass-card">
            <BellRing size={20} />
            <div>
              <strong>Smart Waitlist</strong>
              <span>Auto-notifies next visitor on cancel</span>
            </div>
          </div>
        </div>
      </aside>

      {/* Right Form Panel */}
      <main className="auth-form-panel">
        <div className="auth-card-modern">
          <div className="auth-top-bar">
            <Link to="/" className="back-link" style={{ marginBottom: 0 }}>
              <ArrowLeft size={16} />
              Back to Home
            </Link>
            <Link to="/live-queue" className="badge badge-brand">
              <Sparkles size={13} />
              Live Queue TV
            </Link>
          </div>

          <div className="auth-header" style={{ marginTop: '18px' }}>
            <h1>
              {mode === 'forgot'
                ? 'Reset Your Password'
                : mode === 'login'
                ? `${PORTAL_META[loginPortal].label} Sign In`
                : `Create ${form.role === 'PROVIDER' ? 'Provider' : 'Customer'} Account`}
            </h1>
            <p className="text-muted">
              {mode === 'forgot'
                ? forgotStep === 1
                  ? 'Enter your registered email address to receive a 6-digit reset code.'
                  : 'Enter the 6-digit verification code sent to your email and set a new password.'
                : mode === 'login'
                ? 'Choose your portal and enter your credentials to continue.'
                : 'Register once, then log in manually with your email and password.'}
            </p>
          </div>

          {/* Login / Register Mode Switch */}
          <div className="tab-switch">
            <button
              type="button"
              className={`tab-btn ${mode === 'login' || mode === 'forgot' ? 'tab-btn-active' : ''}`}
              onClick={() => {
                backToLoginMode();
                setSuccessMessage('');
              }}
            >
              Sign In
            </button>
            <button
              type="button"
              className={`tab-btn ${mode === 'register' ? 'tab-btn-active' : ''}`}
              onClick={() => {
                setMode('register');
                setError('');
                setSuccessMessage('');
                navigate('/auth?mode=register', { replace: true });
              }}
            >
              Create Account
            </button>
          </div>

          {/* Portal Selector in Login Mode */}
          {mode === 'login' && (
            <div className="portal-selector">
              {Object.entries(PORTAL_META).map(([key, meta]) => {
                const Icon = meta.icon;
                const active = loginPortal === key;
                return (
                  <button
                    key={key}
                    type="button"
                    className={`portal-chip ${active ? 'portal-chip-active' : ''}`}
                    onClick={() => {
                      setLoginPortal(key);
                      setError('');
                    }}
                  >
                    <Icon size={16} />
                    <span>{meta.label}</span>
                  </button>
                );
              })}
            </div>
          )}

          {successMessage && (
            <div className="alert alert-success">
              <CheckCircle2 size={16} />
              <span>{successMessage}</span>
            </div>
          )}

          {error && (
            <div className="alert alert-danger">
              <AlertCircle size={16} />
              <span>{error}</span>
            </div>
          )}

          {mode === 'forgot' ? (
            <form onSubmit={handleForgotSubmit} className="form-stack">
              <div className="form-group">
                <label>
                  <Mail size={14} style={{ verticalAlign: 'middle', marginRight: '6px' }} />
                  Registered Email Address
                </label>
                <input
                  type="email"
                  name="forgotEmail"
                  value={forgotEmail}
                  onChange={(e) => setForgotEmail(e.target.value)}
                  placeholder="Enter your registered email"
                  readOnly={forgotStep === 2}
                  required
                />
              </div>

              {forgotStep === 2 && (
                <>
                  <div className="form-group">
                    <label>
                      <KeyRound size={14} style={{ verticalAlign: 'middle', marginRight: '6px' }} />
                      6-Digit Verification Code (OTP)
                    </label>
                    <input
                      type="text"
                      name="otpCode"
                      inputMode="numeric"
                      maxLength={6}
                      value={otpCode}
                      onChange={(e) => setOtpCode(e.target.value.replace(/\D/g, ''))}
                      placeholder="Enter 6-digit code from your email"
                      required
                    />
                  </div>

                  <div className="form-group">
                    <label>New Password</label>
                    <div className="password-wrap">
                      <input
                        type={showResetPassword ? 'text' : 'password'}
                        name="newPassword"
                        value={newPassword}
                        onChange={(e) => setNewPassword(e.target.value)}
                        placeholder="Minimum 6 characters"
                        required
                      />
                      <button
                        type="button"
                        className="password-eye-btn"
                        onClick={() => setShowResetPassword((prev) => !prev)}
                        aria-label={showResetPassword ? 'Hide password' : 'Show password'}
                      >
                        {showResetPassword ? <EyeOff size={17} /> : <Eye size={17} />}
                      </button>
                    </div>
                  </div>

                  <div className="form-group">
                    <label>Confirm New Password</label>
                    <input
                      type={showResetPassword ? 'text' : 'password'}
                      name="confirmPassword"
                      value={confirmPassword}
                      onChange={(e) => setConfirmPassword(e.target.value)}
                      placeholder="Re-enter your new password"
                      required
                    />
                  </div>
                </>
              )}

              <button type="submit" className="btn btn-primary btn-full btn-lg" disabled={submitting}>
                {submitting
                  ? 'Please wait...'
                  : forgotStep === 1
                  ? 'Send 6-Digit Reset Code'
                  : 'Verify Code & Reset Password'}
              </button>

              <div
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  gap: '12px',
                  flexWrap: 'wrap',
                  marginTop: '4px',
                }}
              >
                <button
                  type="button"
                  className="btn btn-outline"
                  onClick={() => backToLoginMode()}
                  style={{ display: 'inline-flex', alignItems: 'center', gap: '6px' }}
                >
                  <ArrowLeft size={15} /> Back to Sign In
                </button>
                {forgotStep === 2 && (
                  <button
                    type="button"
                    className="btn btn-outline"
                    onClick={handleResendResetCode}
                    disabled={submitting}
                  >
                    Resend Code
                  </button>
                )}
              </div>
            </form>
          ) : (
          <form onSubmit={handleSubmit} className="form-stack">
            {mode === 'register' && (
              <>
                <div className="form-group">
                  <label>Select Account Type</label>
                  <div className="role-card-grid">
                    <button
                      type="button"
                      className={`role-select-card ${
                        form.role === 'CUSTOMER' ? 'role-select-card-active' : ''
                      }`}
                      onClick={() => setForm((prev) => ({ ...prev, role: 'CUSTOMER' }))}
                    >
                      <User size={18} />
                      <div>
                        <strong>Customer</strong>
                        <span>Book & track queues</span>
                      </div>
                    </button>
                    <button
                      type="button"
                      className={`role-select-card ${
                        form.role === 'PROVIDER' ? 'role-select-card-active' : ''
                      }`}
                      onClick={() => setForm((prev) => ({ ...prev, role: 'PROVIDER' }))}
                    >
                      <Stethoscope size={18} />
                      <div>
                        <strong>Service Provider</strong>
                        <span>Manage slots & queue</span>
                      </div>
                    </button>
                  </div>
                </div>

                <div className="form-row-2">
                  <div className="form-group">
                    <label>Full Name</label>
                    <input
                      type="text"
                      name="fullName"
                      value={form.fullName}
                      onChange={handleChange}
                      placeholder="e.g. Aarav Sharma"
                      required
                    />
                  </div>
                  <div className="form-group">
                    <label>Mobile Number (SMS Alerts)</label>
                    <input
                      type="text"
                      name="phone"
                      value={form.phone}
                      onChange={handleChange}
                      placeholder="e.g. 9876543210"
                    />
                  </div>
                </div>

                {form.role === 'CUSTOMER' && (
                  <div className="form-group">
                    <label>Referral Code (Optional — awards bonus loyalty points)</label>
                    <input
                      type="text"
                      name="referralCode"
                      value={form.referralCode}
                      onChange={handleChange}
                      placeholder="e.g. T9REF12"
                    />
                  </div>
                )}

                {form.role === 'PROVIDER' && (
                  <div className="provider-fields">
                    <div className="provider-fields-title">
                      <Stethoscope size={15} />
                      <span>Provider Onboarding Details</span>
                    </div>
                    {branches.length > 0 && (
                      <div className="form-group">
                        <label>Assign Branch (Optional)</label>
                        <select name="branchId" value={form.branchId} onChange={handleChange}>
                          <option value="">-- Independent / Custom Location --</option>
                          {branches.map((b) => (
                            <option key={b.id} value={b.id}>
                              {b.name} ({b.city})
                            </option>
                          ))}
                        </select>
                      </div>
                    )}
                    <div className="form-row-2">
                      <div className="form-group">
                        <label>Specialization</label>
                        <input
                          type="text"
                          name="specialization"
                          value={form.specialization}
                          onChange={handleChange}
                          placeholder="e.g. Dental Surgeon"
                          required
                        />
                      </div>
                      <div className="form-group">
                        <label>Department / Category</label>
                        <input
                          type="text"
                          name="departmentOrCategory"
                          value={form.departmentOrCategory}
                          onChange={handleChange}
                          placeholder="e.g. Healthcare"
                          required
                        />
                      </div>
                    </div>
                    <div className="form-row-2">
                      <div className="form-group">
                        <label>Clinic / Location</label>
                        <input
                          type="text"
                          name="clinicOrLocation"
                          value={form.clinicOrLocation}
                          onChange={handleChange}
                          placeholder="e.g. Room 204, Main Wing"
                        />
                      </div>
                      <div className="form-group">
                        <label>Avg. Service Time (mins)</label>
                        <input
                          type="number"
                          name="avgServiceMinutes"
                          min="5"
                          max="120"
                          value={form.avgServiceMinutes}
                          onChange={handleChange}
                        />
                      </div>
                    </div>
                  </div>
                )}
              </>
            )}

            <div className="form-group">
              <label>Email Address</label>
              <input
                type="email"
                name="email"
                value={form.email}
                onChange={handleChange}
                placeholder="you@example.com"
                required
              />
            </div>

            <div className="form-group">
              <label>Password</label>
              <div className="password-wrap">
                <input
                  type={showPassword ? 'text' : 'password'}
                  name="password"
                  value={form.password}
                  onChange={handleChange}
                  placeholder="Minimum 6 characters"
                  required
                />
                <button
                  type="button"
                  className="password-eye-btn"
                  onClick={() => setShowPassword((prev) => !prev)}
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                >
                  {showPassword ? <EyeOff size={17} /> : <Eye size={17} />}
                </button>
              </div>
            </div>

            {mode === 'login' && (
              <div style={{ display: 'flex', justifyContent: 'flex-end', marginTop: '-6px' }}>
                <button
                  type="button"
                  onClick={openForgotMode}
                  style={{
                    background: 'transparent',
                    border: 'none',
                    padding: 0,
                    color: 'var(--primary-700, #15803d)',
                    fontSize: '0.85rem',
                    fontWeight: 600,
                    cursor: 'pointer',
                  }}
                >
                  Forgot password?
                </button>
              </div>
            )}

            <button type="submit" className="btn btn-primary btn-full btn-lg" disabled={submitting}>
              {submitting
                ? 'Please wait...'
                : mode === 'login'
                ? `Sign In to ${PORTAL_META[loginPortal].label} Portal`
                : `Create ${form.role === 'PROVIDER' ? 'Provider' : 'Customer'} Account`}
            </button>
          </form>
          )}
        </div>
      </main>
    </div>
  );
}
