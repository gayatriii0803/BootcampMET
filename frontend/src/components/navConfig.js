import {
  LayoutDashboard,
  Search,
  Calendar,
  Clock,
  Bell,
  Users,
  MonitorPlay,
  UserCog,
  BarChart3,
  MessageSquare,
  Award,
  Activity,
} from 'lucide-react';

export const customerNavItems = [
  { label: 'Dashboard', to: '/customer/dashboard', icon: LayoutDashboard },
  { label: 'Browse Providers', to: '/customer/providers', icon: Search },
  { label: 'Voice & Quick Book', to: '/customer/assistant', icon: MessageSquare },
  { label: 'My Appointments', to: '/customer/appointments', icon: Calendar },
  { label: 'Queue Tracking', to: '/customer/queue', icon: Clock },
  { label: 'Rewards & Payments', to: '/customer/rewards', icon: Award },
  { label: 'Live Queue TV', to: '/live-queue', icon: MonitorPlay },
  { label: 'Notifications & Waitlist', to: '/notifications', icon: Bell },
  { label: 'Profile & Password', to: '/profile', icon: UserCog },
];

export const providerNavItems = [
  { label: 'Dashboard', to: '/provider/dashboard', icon: LayoutDashboard },
  { label: 'Sessions & Slots', to: '/provider/slots', icon: Calendar },
  { label: 'Queue Console', to: '/provider/queue', icon: Clock },
  { label: 'Live Queue TV', to: '/live-queue', icon: MonitorPlay },
  { label: 'Notifications', to: '/notifications', icon: Bell },
  { label: 'Profile & Password', to: '/profile', icon: UserCog },
];

export const adminNavItems = [
  { label: 'Dashboard', to: '/admin/dashboard', icon: LayoutDashboard },
  { label: 'Operations Center', to: '/admin/operations', icon: Activity },
  { label: 'Users & Providers', to: '/admin/users', icon: Users },
  { label: 'Analytics & Audit', to: '/admin/insights', icon: BarChart3 },
  { label: 'Live Queue TV', to: '/live-queue', icon: MonitorPlay },
  { label: 'Notifications', to: '/notifications', icon: Bell },
  { label: 'Profile & Password', to: '/profile', icon: UserCog },
];
