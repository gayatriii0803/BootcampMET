import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  Search,
  MapPin,
  Clock,
  CalendarDays,
  Stethoscope,
  ArrowRight,
  Star,
  Heart,
} from 'lucide-react';
import DashboardLayout from '../../components/DashboardLayout';
import EmptyState from '../../components/EmptyState';
import SmartRecommendationsWidget from '../../components/SmartRecommendationsWidget';
import UserAvatar from '../../components/UserAvatar';
import { customerNavItems } from '../../components/navConfig';
import { getDepartmentsApi, getProvidersApi } from '../../api/providerApi';
import { getBranchesApi } from '../../api/branchApi';
import { addFavoriteApi, getMyFavoritesApi, removeFavoriteApi } from '../../api/favoriteApi';
import { getProviderCrowdInsightsApi } from '../../api/intelligenceApi';

export default function ProviderListingPage() {
  const [searchParams] = useSearchParams();
  const initialQuery = searchParams.get('q') || '';

  const [providers, setProviders] = useState([]);
  const [crowdMap, setCrowdMap] = useState({});
  const [departments, setDepartments] = useState([]);
  const [branches, setBranches] = useState([]);
  const [favoriteIds, setFavoriteIds] = useState([]);
  const [query, setQuery] = useState(initialQuery);
  const [department, setDepartment] = useState('');
  const [branchId, setBranchId] = useState('');
  const [availableOnly, setAvailableOnly] = useState(false);
  const [favoritesOnly, setFavoritesOnly] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadData = async (filters = { q: query, department, branchId, availableOnly }) => {
    setLoading(true);
    setError('');
    try {
      const [provRes, deptRes, branchRes, favRes, crowdRes] = await Promise.all([
        getProvidersApi(filters),
        getDepartmentsApi(),
        getBranchesApi({ activeOnly: true }).catch(() => ({ data: [] })),
        getMyFavoritesApi().catch(() => ({ data: [] })),
        getProviderCrowdInsightsApi({
          branchId: filters.branchId || undefined,
          department: filters.department || undefined,
        }).catch(() => ({ data: [] })),
      ]);
      setProviders(provRes.data || []);
      const cMap = {};
      (crowdRes.data || []).forEach((c) => {
        cMap[c.providerId] = c;
      });
      setCrowdMap(cMap);
      setDepartments(deptRes.data || []);
      setBranches(branchRes.data || []);
      setFavoriteIds(favRes.data || []);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load providers');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    const qParam = searchParams.get('q') || '';
    setQuery(qParam);
    loadData({ q: qParam, department: '', branchId: '', availableOnly: false });
  }, [searchParams]);

  const handleFilterSubmit = (e) => {
    e.preventDefault();
    loadData({ q: query, department, branchId, availableOnly });
  };

  const toggleFavorite = async (providerId) => {
    const isFav = favoriteIds.includes(providerId);
    try {
      if (isFav) {
        await removeFavoriteApi(providerId);
        setFavoriteIds((prev) => prev.filter((id) => id !== providerId));
      } else {
        await addFavoriteApi(providerId);
        setFavoriteIds((prev) => [...prev, providerId]);
      }
    } catch {
      // Ignore transient errors
    }
  };

  const displayedProviders = favoritesOnly
    ? providers.filter((p) => favoriteIds.includes(p.id))
    : providers;

  return (
    <DashboardLayout
      title="Browse Service Providers"
      subtitle="Search specialists, bookmark favorites, check ratings, and view open slots"
      navItems={customerNavItems}
    >
      <SmartRecommendationsWidget initialDepartment={department} />

      <form className="card filter-bar" onSubmit={handleFilterSubmit}>
        <div className="search-input-wrap">
          <Search size={16} className="search-icon" />
          <input
            type="text"
            placeholder="Search by provider name, specialization, or location..."
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
        </div>

        <select
          value={department}
          onChange={(e) => {
            const val = e.target.value;
            setDepartment(val);
            loadData({ q: query, department: val, branchId, availableOnly });
          }}
        >
          <option value="">All Categories</option>
          {departments.map((dept) => (
            <option key={dept} value={dept}>
              {dept}
            </option>
          ))}
        </select>

        <select
          value={branchId}
          onChange={(e) => {
            const val = e.target.value;
            setBranchId(val);
            loadData({ q: query, department, branchId: val, availableOnly });
          }}
          aria-label="Filter by Branch"
        >
          <option value="">All Branches</option>
          {branches.map((b) => (
            <option key={b.id} value={b.id}>
              {b.name} ({b.city})
            </option>
          ))}
        </select>

        <label className="checkbox-inline">
          <input
            type="checkbox"
            checked={availableOnly}
            onChange={(e) => {
              const checked = e.target.checked;
              setAvailableOnly(checked);
              loadData({ q: query, department, branchId, availableOnly: checked });
            }}
          />
          <span>Available only</span>
        </label>

        <label className="checkbox-inline">
          <input
            type="checkbox"
            checked={favoritesOnly}
            onChange={(e) => setFavoritesOnly(e.target.checked)}
          />
          <span>Favorites ({favoriteIds.length})</span>
        </label>

        <button type="submit" className="btn btn-primary">
          Search
        </button>
      </form>

      {error && (
        <div className="alert alert-danger" style={{ marginTop: '16px' }}>
          {error}
        </div>
      )}

      {loading ? (
        <div className="card" style={{ marginTop: '20px' }}>
          <p className="text-muted">Loading providers...</p>
        </div>
      ) : displayedProviders.length === 0 ? (
        <div style={{ marginTop: '20px' }}>
          <EmptyState
            icon={Stethoscope}
            title="No providers match your filter"
            description="Try clearing your search, category, or favorites filter to view all registered providers."
          />
        </div>
      ) : (
        <div className="card-grid-3" style={{ marginTop: '20px' }}>
          {displayedProviders.map((provider) => {
            const isFav = favoriteIds.includes(provider.id);
            return (
              <div key={provider.id} className="card provider-card">
                <div className="provider-card-head">
                  <div style={{ display: 'flex', gap: '12px', alignItems: 'center' }}>
                    <UserAvatar src={provider.profileImageUrl} name={provider.fullName} size={48} />
                    <div>
                      <span className="badge badge-brand">{provider.departmentOrCategory}</span>
                      <h3 className="provider-name">{provider.fullName}</h3>
                      <p className="provider-spec">{provider.specialization}</p>
                    </div>
                  </div>
                  <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'flex-end', gap: '8px' }}>
                    <button
                      type="button"
                      className={`fav-heart-btn ${isFav ? 'fav-heart-active' : ''}`}
                      onClick={() => toggleFavorite(provider.id)}
                      title={isFav ? 'Remove from favorites' : 'Save to favorites'}
                    >
                      <Heart size={16} fill={isFav ? 'currentColor' : 'none'} />
                    </button>
                    <span
                      className={`badge ${provider.isAvailable ? 'badge-success' : 'badge-danger'}`}
                    >
                      {provider.isAvailable ? 'Available' : 'Unavailable'}
                    </span>
                  </div>
                </div>

                {provider.bio && <p className="provider-bio">{provider.bio}</p>}

                <div className="provider-meta-list">
                  <div className="meta-row">
                    <MapPin size={15} />
                    <span>
                      {provider.branchName
                        ? `${provider.branchName} (${provider.branchCity || ''})`
                        : provider.clinicOrLocation || 'Location not specified'}
                    </span>
                  </div>
                  <div className="meta-row">
                    <Clock size={15} />
                    <span>
                      Avg. {provider.avgServiceMinutes} mins • Fee: INR {provider.consultationFee ?? 500}
                    </span>
                  </div>
                  <div className="meta-row">
                    <CalendarDays size={15} />
                    <span>{provider.availableSlotCount} upcoming open slots</span>
                  </div>
                  <div className="meta-row">
                    <Star size={15} style={{ color: '#eab308' }} />
                    <span>
                      {provider.reviewCount > 0
                        ? `${provider.averageRating} ★ (${provider.reviewCount} reviews)`
                        : 'No reviews yet'}
                    </span>
                  </div>
                </div>

                {crowdMap[provider.id] && (
                  <div
                    style={{
                      marginTop: '12px',
                      padding: '10px 12px',
                      borderRadius: '10px',
                      background: 'var(--bg-muted)',
                      border: '1px solid var(--border-color)',
                      fontSize: '0.82rem',
                    }}
                  >
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '6px' }}>
                      <span>Expected Crowd Today:</span>
                      <span
                        className={`badge ${
                          crowdMap[provider.id].expectedCrowdLevel === 'HIGH'
                            ? 'badge-danger'
                            : crowdMap[provider.id].expectedCrowdLevel === 'MODERATE'
                              ? 'badge-warning'
                              : 'badge-success'
                        }`}
                      >
                        {crowdMap[provider.id].expectedCrowdLevel} (~{crowdMap[provider.id].predictedWaitMinutes}m wait)
                      </span>
                    </div>
                    <p className="text-muted" style={{ marginTop: '5px', fontSize: '0.78rem' }}>
                      {crowdMap[provider.id].lessCrowdedRecommendation}
                    </p>
                    {crowdMap[provider.id].recommendedAlternativeProviderId && (
                      <div style={{ marginTop: '6px', color: '#0369a1', fontWeight: 500 }}>
                        Lower wait option:{' '}
                        <Link
                          to={`/customer/providers/${crowdMap[provider.id].recommendedAlternativeProviderId}/slots`}
                          style={{ textDecoration: 'underline', fontWeight: 600 }}
                        >
                          {crowdMap[provider.id].recommendedAlternativeProviderName}
                        </Link>
                      </div>
                    )}
                  </div>
                )}

                <Link
                  to={`/customer/providers/${provider.id}/slots`}
                  className="btn btn-primary btn-full"
                  style={{ marginTop: '16px' }}
                >
                  View Available Slots
                  <ArrowRight size={16} />
                </Link>
              </div>
            );
          })}
        </div>
      )}
    </DashboardLayout>
  );
}
