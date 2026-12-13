import { Navigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function ProtectedRoute({ allowedRoles, children }) {
  const { isAuthenticated, loading, user, getDashboardPath } = useAuth();

  if (loading) {
    return (
      <div className="setup-shell">
        <div className="setup-card" style={{ maxWidth: '420px', textAlign: 'center' }}>
          <p className="text-muted">Verifying your session...</p>
        </div>
      </div>
    );
  }

  if (!isAuthenticated) {
    return <Navigate to="/auth" replace />;
  }

  if (allowedRoles && !allowedRoles.includes(user.role)) {
    return <Navigate to={getDashboardPath(user.role)} replace />;
  }

  return children;
}
