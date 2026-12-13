import { Link } from 'react-router-dom';
import {
  CalendarCheck2,
  Clock,
  ShieldCheck,
  Users,
  BellRing,
  ArrowRight,
} from 'lucide-react';
import { useAuth } from '../../context/AuthContext';

export default function LandingPage() {
  const { isAuthenticated, user, getDashboardPath } = useAuth();

  return (
    <div className="landing-page">
      <header className="landing-nav">
        <div className="container nav-inner">
          <div className="brand-inline">
            <div className="brand-icon">
              <CalendarCheck2 size={20} />
            </div>
            <div>
              <span className="brand-name">QueueFlow</span>
              <span className="brand-tag">Smart Scheduling & Queues</span>
            </div>
          </div>

          <div className="nav-actions">
            <Link to="/kiosk" className="btn btn-outline">
              Lobby Kiosk
            </Link>
            <Link to="/live-queue" className="btn btn-outline">
              Live Queue TV
            </Link>
            {isAuthenticated ? (
              <Link to={getDashboardPath(user.role)} className="btn btn-primary">
                Go to Dashboard
                <ArrowRight size={16} />
              </Link>
            ) : (
              <>
                <Link to="/auth?mode=login" className="btn btn-outline">
                  Sign In
                </Link>
                <Link to="/auth?mode=register" className="btn btn-primary">
                  Get Started
                  <ArrowRight size={16} />
                </Link>
              </>
            )}
          </div>
        </div>
      </header>

      <main>
        <section className="hero-section">
          <div className="container hero-grid">
            <div>
              <span className="badge badge-brand">
                <CalendarCheck2 size={14} />
                Appointment Booking & Live Queue Platform
              </span>
              <h1 className="hero-title">
                Book Appointments Without Clashes. Track Queues in Real Time.
              </h1>
              <p className="hero-description">
                QueueFlow brings together clash-free calendar scheduling, digital QR check-in
                passes, live wait-time tracking, and automatic waitlist reallocation whenever a
                slot opens up.
              </p>

              <div className="hero-cta">
                <Link to="/auth?mode=register" className="btn btn-primary btn-lg">
                  Create Free Account
                  <ArrowRight size={18} />
                </Link>
                <Link to="/auth?mode=login&portal=provider" className="btn btn-soft-primary btn-lg">
                  Provider Portal Login
                </Link>
                <Link to="/auth?mode=login" className="btn btn-outline btn-lg">
                  Customer / Admin Sign In
                </Link>
              </div>
            </div>

            <div className="hero-preview card">
              <div className="preview-header">
                <span className="badge badge-success">Live Queue Preview</span>
                <span className="text-muted">Token #T9-04</span>
              </div>
              <div className="preview-stat-row">
                <div className="mini-stat">
                  <span className="mini-label">Queue Position</span>
                  <strong className="mini-value">#2</strong>
                </div>
                <div className="mini-stat">
                  <span className="mini-label">Estimated Wait</span>
                  <strong className="mini-value">15 mins</strong>
                </div>
              </div>
              <div className="preview-list">
                <div className="preview-item">
                  <span>Clash-Free Slot Lock</span>
                  <span className="badge badge-brand">Active</span>
                </div>
                <div className="preview-item">
                  <span>Smart Waiting List</span>
                  <span className="badge badge-success">Auto-Notify</span>
                </div>
                <div className="preview-item">
                  <span>Role-Based Security</span>
                  <span className="badge badge-brand">JWT + RBAC</span>
                </div>
              </div>
            </div>
          </div>
        </section>

        <section className="features-section">
          <div className="container">
            <h2 className="section-title">Designed for Every Role</h2>
            <p className="section-subtitle">
              Dedicated dashboards for Customers, Service Providers, and Administrators.
            </p>

            <div className="card-grid-3">
              <div className="card feature-card">
                <div className="feature-icon">
                  <Clock size={22} />
                </div>
                <h3>Smart Queue & ETA</h3>
                <p>
                  Customers see live token numbers and estimated waiting times calculated from
                  queue position and provider service duration.
                </p>
              </div>

              <div className="card feature-card">
                <div className="feature-icon">
                  <BellRing size={22} />
                </div>
                <h3>Smart Waiting List</h3>
                <p>
                  Slots full? Join the waiting list and receive instant in-app notifications when
                  another customer cancels.
                </p>
              </div>

              <div className="card feature-card">
                <div className="feature-icon">
                  <ShieldCheck size={22} />
                </div>
                <h3>Provider & Admin Control</h3>
                <p>
                  Providers manage slots and live check-ins, while Admins monitor platform
                  statistics, queues, and accounts.
                </p>
              </div>
            </div>
          </div>
        </section>
      </main>

      <footer className="landing-footer">
        <div className="container footer-inner">
          <div className="brand-inline">
            <Users size={16} />
            <span>QueueFlow — Smart Appointment & Queue Management</span>
          </div>
          <span className="text-muted">Spring Boot 3 • MySQL 8.0 • React + Vite</span>
        </div>
      </footer>
    </div>
  );
}
