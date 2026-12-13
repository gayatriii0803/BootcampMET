import { useEffect, useState } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { Bell, Calendar, CalendarCheck2, Menu, Moon, Search, Sun, X } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { getUnreadNotificationCountApi } from '../api/notificationApi';
import { applyTheme, getInitialTheme } from '../utils/theme';
import FloatingConciergeWidget from './FloatingConciergeWidget';
import UserAvatar from './UserAvatar';

export default function DashboardLayout({ title, subtitle, navItems, children }) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [unreadCount, setUnreadCount] = useState(0);
  const [quickSearch, setQuickSearch] = useState('');
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [theme, setTheme] = useState(getInitialTheme);

  const todayFormatted = new Date().toISOString().split('T')[0];

  useEffect(() => {
    applyTheme(theme);
  }, [theme]);

  useEffect(() => {
    let active = true;
    const fetchUnread = async () => {
      try {
        const res = await getUnreadNotificationCountApi();
        if (active) {
          setUnreadCount(res.data?.unreadCount || 0);
        }
      } catch {
        // Ignore transient badge fetch errors
      }
    };
    fetchUnread();
    const timer = setInterval(fetchUnread, 20000);
    return () => {
      active = false;
      clearInterval(timer);
    };
  }, []);

  const handleLogout = () => {
    logout();
    navigate('/auth');
  };

  const handleQuickSearch = (e) => {
    e.preventDefault();
    const q = quickSearch.trim();
    if (user?.role === 'CUSTOMER') {
      navigate(q ? `/customer/providers?q=${encodeURIComponent(q)}` : '/customer/providers');
    } else if (user?.role === 'ADMIN') {
      navigate(q ? `/admin/users?q=${encodeURIComponent(q)}` : '/admin/users');
    } else {
      navigate('/provider/slots');
    }
  };

  return (
    <div className="app-layout">
      {mobileMenuOpen && (
        <div
          className="mobile-drawer-backdrop"
          onClick={() => setMobileMenuOpen(false)}
        />
      )}

      <aside className={`sidebar ${mobileMenuOpen ? 'sidebar-open' : ''}`}>
        <div className="sidebar-profile-block">
          <div className="sidebar-user-row">
            <UserAvatar
              src={user?.profileImageUrl}
              name={user?.fullName || 'U'}
              size={44}
            />
            <div className="user-meta" style={{ flex: 1 }}>
              <div className="user-name-lg">{user?.fullName}</div>
              <div className="user-email-sm">{user?.email}</div>
            </div>
            <button
              type="button"
              className="mobile-close-btn"
              onClick={() => setMobileMenuOpen(false)}
              aria-label="Close navigation"
            >
              <X size={18} />
            </button>
          </div>

          <button type="button" className="btn-logout-soft" onClick={handleLogout}>
            Log out
          </button>
        </div>

        <nav className="sidebar-nav">
          {navItems.map((item) => {
            const Icon = item.icon;
            return (
              <NavLink
                key={item.to}
                to={item.to}
                onClick={() => setMobileMenuOpen(false)}
                className={({ isActive }) =>
                  `nav-item ${isActive ? 'nav-item-active' : ''}`
                }
              >
                <Icon size={18} />
                <span>{item.label}</span>
              </NavLink>
            );
          })}
        </nav>

        <div className="sidebar-brand-footer">
          <Link to="/" className="brand-inline">
            <div className="brand-icon-sm">
              <CalendarCheck2 size={16} />
            </div>
            <div>
              <div className="brand-name-sm">QueueFlow</div>
              <div className="brand-sub">Appointment & Queue Platform</div>
            </div>
          </Link>
        </div>
      </aside>

      <main className="main-content">
        <header className="topbar">
          <div className="topbar-left-wrap">
            <button
              type="button"
              className="mobile-menu-btn"
              onClick={() => setMobileMenuOpen(true)}
              aria-label="Open navigation"
            >
              <Menu size={20} />
            </button>

            <form className="topbar-search" onSubmit={handleQuickSearch}>
              <div className="search-input-wrap">
                <Search size={16} className="search-icon" />
                <input
                  type="text"
                  value={quickSearch}
                  onChange={(e) => setQuickSearch(e.target.value)}
                  placeholder={
                    user?.role === 'CUSTOMER'
                      ? 'Search Provider name or Specialization...'
                      : user?.role === 'ADMIN'
                      ? 'Search Users, Providers or Booking Ref...'
                      : 'Jump to Sessions & Slots...'
                  }
                />
              </div>
              <button type="submit" className="btn btn-soft-primary">
                Search
              </button>
            </form>
          </div>

          <div className="topbar-right">
            <div className="today-date-box">
              <span className="today-label">Today&apos;s Date</span>
              <strong className="today-value">{todayFormatted}</strong>
            </div>
            <div className="date-icon-box" title={todayFormatted}>
              <Calendar size={18} />
            </div>
            <button
              type="button"
              className="notif-bell-btn"
              onClick={() => setTheme((prev) => (prev === 'dark' ? 'light' : 'dark'))}
              title={theme === 'dark' ? 'Switch to Light Mode' : 'Switch to Dark Mode'}
              aria-label="Toggle Dark Mode"
            >
              {theme === 'dark' ? <Sun size={18} /> : <Moon size={18} />}
            </button>
            <Link to="/notifications" className="notif-bell-btn" title="View Notifications">
              <Bell size={18} />
              {unreadCount > 0 && <span className="notif-count">{unreadCount}</span>}
            </Link>
          </div>
        </header>

        <section className="page-body">
          <div className="page-heading-bar">
            <div>
              <h1 className="page-title">{title}</h1>
              {subtitle && <p className="page-subtitle">{subtitle}</p>}
            </div>
            <span className="badge badge-brand">{user?.role} PORTAL</span>
          </div>
          {children}
        </section>
      </main>
      {user?.role === 'CUSTOMER' && <FloatingConciergeWidget />}
    </div>
  );
}
