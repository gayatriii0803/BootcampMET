import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Clock, Star, CalendarCheck2, MapPin, ArrowRight } from 'lucide-react';
import { getRecommendationsApi } from '../api/recommendationApi';
import { getDepartmentsApi, getProvidersApi } from '../api/providerApi';
import { getBranchesApi } from '../api/branchApi';

const tomorrowStr = () => {
  const d = new Date();
  d.setDate(d.getDate() + 1);
  return d.toISOString().split('T')[0];
};

export default function SmartRecommendationsWidget({ initialDepartment = '', compact = false }) {
  const [preferredDate, setPreferredDate] = useState(tomorrowStr());
  const [preferredTime, setPreferredTime] = useState('');
  const [department, setDepartment] = useState(initialDepartment);
  const [providerId, setProviderId] = useState('');
  const [branchId, setBranchId] = useState('');
  const [departments, setDepartments] = useState([]);
  const [providers, setProviders] = useState([]);
  const [branches, setBranches] = useState([]);
  const [recs, setRecs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadRecommendations = async (
    overrides = {
      preferredDate,
      preferredTime,
      department,
      providerId,
      branchId,
    }
  ) => {
    setLoading(true);
    setError('');
    try {
      const res = await getRecommendationsApi({
        preferredDate: overrides.preferredDate || undefined,
        preferredTime: overrides.preferredTime || undefined,
        department: overrides.department || undefined,
        providerId: overrides.providerId || undefined,
        branchId: overrides.branchId || undefined,
        limit: compact ? 3 : 6,
      });
      setRecs(res.data || []);
    } catch (err) {
      setError(err.response?.data?.message || 'Could not compute slot recommendations');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    Promise.all([
      getDepartmentsApi().catch(() => ({ data: [] })),
      getProvidersApi({ availableOnly: true }).catch(() => ({ data: [] })),
      getBranchesApi({ activeOnly: true }).catch(() => ({ data: [] })),
    ]).then(([deptRes, provRes, branchRes]) => {
      setDepartments(deptRes.data || []);
      setProviders(provRes.data || []);
      setBranches(branchRes.data || []);
    });
    loadRecommendations();
  }, []);

  const handleFind = (e) => {
    e.preventDefault();
    loadRecommendations({ preferredDate, preferredTime, department, providerId, branchId });
  };

  const crowdBadge = (level) => {
    if (level === 'LOW_TRAFFIC') return { text: 'Less Busy', cls: 'badge-success' };
    if (level === 'MODERATE') return { text: 'Balanced', cls: 'badge-brand' };
    return { text: 'Busy', cls: 'badge-warning' };
  };

  return (
    <div className="card" style={{ marginBottom: '22px' }}>
      <div className="table-header-bar" style={{ marginBottom: '12px' }}>
        <div>
          <h3 className="edoc-panel-title">
            <CalendarCheck2 size={16} style={{ verticalAlign: 'middle', marginRight: '6px', color: 'var(--brand-primary)' }} />
            Recommended Open Slots
          </h3>
          <p className="edoc-panel-sub">
            Ranked by your preferred schedule, low queue traffic, and patient ratings
          </p>
        </div>
      </div>

      <form
        onSubmit={handleFind}
        style={{ display: 'flex', gap: '10px', flexWrap: 'wrap', alignItems: 'center', marginBottom: '14px' }}
      >
        <input
          type="date"
          className="compact-input"
          value={preferredDate}
          min={new Date().toISOString().split('T')[0]}
          onChange={(e) => setPreferredDate(e.target.value)}
          aria-label="Preferred Date"
        />
        <input
          type="time"
          className="compact-input"
          value={preferredTime}
          onChange={(e) => setPreferredTime(e.target.value)}
          aria-label="Preferred Time"
          title="Optional preferred time"
        />
        <select
          className="compact-input"
          value={department}
          onChange={(e) => setDepartment(e.target.value)}
          aria-label="Department"
        >
          <option value="">All Specialties</option>
          {departments.map((d) => (
            <option key={d} value={d}>
              {d}
            </option>
          ))}
        </select>
        <select
          className="compact-input"
          value={branchId}
          onChange={(e) => setBranchId(e.target.value)}
          aria-label="Branch"
        >
          <option value="">All Branches</option>
          {branches.map((b) => (
            <option key={b.id} value={b.id}>
              {b.name} ({b.city})
            </option>
          ))}
        </select>
        <select
          className="compact-input"
          value={providerId}
          onChange={(e) => setProviderId(e.target.value)}
          aria-label="Preferred Provider"
        >
          <option value="">Any Available Provider</option>
          {providers.map((p) => (
            <option key={p.id} value={p.id}>
              {p.fullName} ({p.specialization})
            </option>
          ))}
        </select>
        <button type="submit" className="btn btn-primary btn-sm">
          Find Best Slots
        </button>
      </form>

      {error && <div className="alert alert-danger">{error}</div>}

      {loading ? (
        <p className="text-muted" style={{ fontSize: '0.86rem' }}>
          Analyzing open slots, queue load, and ratings...
        </p>
      ) : recs.length === 0 ? (
        <p className="text-muted" style={{ fontSize: '0.86rem' }}>
          No open slots match these filters in the next 14 days. Try clearing the department filter or join a date waitlist.
        </p>
      ) : (
        <div
          style={{
            display: 'grid',
            gridTemplateColumns: 'repeat(auto-fit, minmax(260px, 1fr))',
            gap: '12px',
          }}
        >
          {recs.map((rec) => {
            const crowd = crowdBadge(rec.crowdLevel);
            return (
              <div
                key={rec.slotId}
                style={{
                  border: '1px solid var(--border-color)',
                  borderRadius: '10px',
                  padding: '12px 14px',
                  background: 'var(--bg-muted)',
                  display: 'flex',
                  flexDirection: 'column',
                  justifyContent: 'space-between',
                  gap: '10px',
                }}
              >
                <div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '6px', flexWrap: 'wrap' }}>
                    <span className={`badge ${crowd.cls}`}>{crowd.text}</span>
                    {rec.alternativeProvider && (
                      <span className="badge badge-brand">Alternative Match</span>
                    )}
                  </div>

                  <div style={{ marginTop: '8px' }}>
                    <strong style={{ fontSize: '0.96rem' }}>{rec.providerName}</strong>
                    <div className="text-muted" style={{ fontSize: '0.8rem' }}>
                      {rec.specialization} • {rec.departmentOrCategory}
                    </div>
                  </div>

                  <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap', marginTop: '8px', fontSize: '0.82rem' }}>
                    <span>
                      <CalendarCheck2 size={13} style={{ verticalAlign: 'middle', marginRight: '3px' }} />
                      <strong>{rec.slotDate}</strong>
                    </span>
                    <span>
                      <Clock size={13} style={{ verticalAlign: 'middle', marginRight: '3px' }} />
                      {rec.startTime?.slice(0, 5)} – {rec.endTime?.slice(0, 5)}
                    </span>
                  </div>

                  <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap', marginTop: '4px', fontSize: '0.78rem' }} className="text-muted">
                    <span>
                      <Star size={12} style={{ color: '#eab308', verticalAlign: 'middle' }} />{' '}
                      {rec.reviewCount > 0 ? `${rec.averageRating} (${rec.reviewCount})` : 'New'}
                    </span>
                    <span>~{rec.avgServiceMinutes}m visit</span>
                    {rec.clinicOrLocation && (
                      <span>
                        <MapPin size={12} style={{ verticalAlign: 'middle' }} /> {rec.clinicOrLocation}
                      </span>
                    )}
                  </div>

                  {rec.tags?.length > 0 && (
                    <div style={{ display: 'flex', gap: '4px', flexWrap: 'wrap', marginTop: '8px' }}>
                      {rec.tags.slice(0, 3).map((t) => (
                        <span
                          key={t}
                          style={{
                            fontSize: '0.72rem',
                            padding: '2px 7px',
                            borderRadius: '999px',
                            background: '#e0f2fe',
                            color: '#0369a1',
                            fontWeight: 600,
                          }}
                        >
                          {t}
                        </span>
                      ))}
                    </div>
                  )}

                  {rec.explanation && (
                    <p className="text-muted" style={{ fontSize: '0.77rem', marginTop: '8px', lineHeight: 1.4 }}>
                      {rec.explanation}
                    </p>
                  )}
                </div>

                <Link
                  to={`/customer/book/${rec.slotId}`}
                  className="btn btn-primary btn-sm btn-full"
                >
                  Review & Confirm Booking <ArrowRight size={13} />
                </Link>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
