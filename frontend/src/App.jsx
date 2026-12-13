import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import ProtectedRoute from './components/ProtectedRoute';
import LandingPage from './pages/public/LandingPage';
import LoginRegisterPage from './pages/public/LoginRegisterPage';
import PublicQueueBoardPage from './pages/public/PublicQueueBoardPage';
import KioskCheckInPage from './pages/public/KioskCheckInPage';
import ProfileSettingsPage from './pages/common/ProfileSettingsPage';
import CustomerDashboard from './pages/customer/CustomerDashboard';
import ProviderListingPage from './pages/customer/ProviderListingPage';
import AvailableSlotsPage from './pages/customer/AvailableSlotsPage';
import BookAppointmentPage from './pages/customer/BookAppointmentPage';
import MyAppointmentsPage from './pages/customer/MyAppointmentsPage';
import QueueTrackingPage from './pages/customer/QueueTrackingPage';
import AssistantPage from './pages/customer/AssistantPage';
import RewardsPaymentsPage from './pages/customer/RewardsPaymentsPage';
import NotificationsPage from './pages/customer/NotificationsPage';
import ProviderDashboard from './pages/provider/ProviderDashboard';
import SlotManagementPage from './pages/provider/SlotManagementPage';
import QueueManagementPage from './pages/provider/QueueManagementPage';
import AdminDashboard from './pages/admin/AdminDashboard';
import AdminInsightsPage from './pages/admin/AdminInsightsPage';
import OperationsCenterPage from './pages/admin/OperationsCenterPage';
import UserProviderManagementPage from './pages/admin/UserProviderManagementPage';

function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/" element={<LandingPage />} />
          <Route path="/auth" element={<LoginRegisterPage />} />
          <Route path="/live-queue" element={<PublicQueueBoardPage />} />
          <Route path="/kiosk" element={<KioskCheckInPage />} />

          {/* Shared Authenticated Routes */}
          <Route
            path="/profile"
            element={
              <ProtectedRoute allowedRoles={['CUSTOMER', 'PROVIDER', 'ADMIN']}>
                <ProfileSettingsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/notifications"
            element={
              <ProtectedRoute allowedRoles={['CUSTOMER', 'PROVIDER', 'ADMIN']}>
                <NotificationsPage />
              </ProtectedRoute>
            }
          />

          {/* Customer Routes */}
          <Route
            path="/customer/dashboard"
            element={
              <ProtectedRoute allowedRoles={['CUSTOMER']}>
                <CustomerDashboard />
              </ProtectedRoute>
            }
          />
          <Route
            path="/customer/providers"
            element={
              <ProtectedRoute allowedRoles={['CUSTOMER']}>
                <ProviderListingPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/customer/providers/:providerId/slots"
            element={
              <ProtectedRoute allowedRoles={['CUSTOMER']}>
                <AvailableSlotsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/customer/book/:slotId"
            element={
              <ProtectedRoute allowedRoles={['CUSTOMER']}>
                <BookAppointmentPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/customer/appointments"
            element={
              <ProtectedRoute allowedRoles={['CUSTOMER']}>
                <MyAppointmentsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/customer/queue"
            element={
              <ProtectedRoute allowedRoles={['CUSTOMER']}>
                <QueueTrackingPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/customer/assistant"
            element={
              <ProtectedRoute allowedRoles={['CUSTOMER']}>
                <AssistantPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/customer/rewards"
            element={
              <ProtectedRoute allowedRoles={['CUSTOMER']}>
                <RewardsPaymentsPage />
              </ProtectedRoute>
            }
          />

          {/* Provider Routes */}
          <Route
            path="/provider/dashboard"
            element={
              <ProtectedRoute allowedRoles={['PROVIDER']}>
                <ProviderDashboard />
              </ProtectedRoute>
            }
          />
          <Route
            path="/provider/slots"
            element={
              <ProtectedRoute allowedRoles={['PROVIDER']}>
                <SlotManagementPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/provider/queue"
            element={
              <ProtectedRoute allowedRoles={['PROVIDER']}>
                <QueueManagementPage />
              </ProtectedRoute>
            }
          />

          {/* Admin Routes */}
          <Route
            path="/admin/dashboard"
            element={
              <ProtectedRoute allowedRoles={['ADMIN']}>
                <AdminDashboard />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin/operations"
            element={
              <ProtectedRoute allowedRoles={['ADMIN']}>
                <OperationsCenterPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin/users"
            element={
              <ProtectedRoute allowedRoles={['ADMIN']}>
                <UserProviderManagementPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin/insights"
            element={
              <ProtectedRoute allowedRoles={['ADMIN']}>
                <AdminInsightsPage />
              </ProtectedRoute>
            }
          />

          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}

export default App;
