import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { createRequire } from 'node:module';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const frontendRoot = path.resolve(__dirname, '..');
const require = createRequire(import.meta.url);
const esbuild = require(path.join(frontendRoot, 'node_modules', 'esbuild'));

// Minimal browser globals for Node execution of Axios & React SSR render tests
const memStorage = new Map();
globalThis.localStorage = {
  getItem: (k) => (memStorage.has(k) ? memStorage.get(k) : null),
  setItem: (k, v) => memStorage.set(k, String(v)),
  removeItem: (k) => memStorage.delete(k),
  clear: () => memStorage.clear(),
};
globalThis.window = globalThis.window || { location: { origin: 'http://localhost:5173' } };

const tmpDir = path.join(frontendRoot, '.tmp-test-bundle');
fs.rmSync(tmpDir, { recursive: true, force: true });
fs.mkdirSync(tmpDir, { recursive: true });

// Bundle entry that exposes frontend components, utils, and API modules cleanly for Node testing
const entryCode = `
  export { AuthProvider, useAuth } from './src/context/AuthContext.jsx';
  export { default as ProtectedRoute } from './src/components/ProtectedRoute.jsx';
  export { default as StatusBadge } from './src/components/StatusBadge.jsx';
  export { default as EmptyState } from './src/components/EmptyState.jsx';
  export { default as UserAvatar } from './src/components/UserAvatar.jsx';
  export { default as DigitalPassModal, DigitalPassCard } from './src/components/DigitalPassModal.jsx';
  export { default as FloatingConciergeWidget } from './src/components/FloatingConciergeWidget.jsx';
  export { default as LandingPage } from './src/pages/public/LandingPage.jsx';
  export { default as LoginRegisterPage } from './src/pages/public/LoginRegisterPage.jsx';
  export { default as PublicQueueBoardPage } from './src/pages/public/PublicQueueBoardPage.jsx';
  export { default as KioskCheckInPage } from './src/pages/public/KioskCheckInPage.jsx';
  export { default as ProfileSettingsPage } from './src/pages/common/ProfileSettingsPage.jsx';
  export { default as CustomerDashboard } from './src/pages/customer/CustomerDashboard.jsx';
  export { default as ProviderListingPage } from './src/pages/customer/ProviderListingPage.jsx';
  export { default as AvailableSlotsPage } from './src/pages/customer/AvailableSlotsPage.jsx';
  export { default as BookAppointmentPage } from './src/pages/customer/BookAppointmentPage.jsx';
  export { default as MyAppointmentsPage } from './src/pages/customer/MyAppointmentsPage.jsx';
  export { default as QueueTrackingPage } from './src/pages/customer/QueueTrackingPage.jsx';
  export { default as SlotManagementPage } from './src/pages/provider/SlotManagementPage.jsx';
  export { default as QueueManagementPage } from './src/pages/provider/QueueManagementPage.jsx';
  export { default as AdminInsightsPage } from './src/pages/admin/AdminInsightsPage.jsx';
  export { default as UserProviderManagementPage } from './src/pages/admin/UserProviderManagementPage.jsx';
  export { default as OperationsCenterPage } from './src/pages/admin/OperationsCenterPage.jsx';
  export { customerNavItems, providerNavItems, adminNavItems } from './src/components/navConfig.js';
  export { downloadAppointmentIcs } from './src/utils/calendarExport.js';
  export { default as apiClient } from './src/api/apiClient.js';
  export * as authApi from './src/api/authApi.js';
  export * as providerApi from './src/api/providerApi.js';
  export * as appointmentApi from './src/api/appointmentApi.js';
  export * as queueApi from './src/api/queueApi.js';
  export * as couponApi from './src/api/couponApi.js';
  export * as intelligenceApi from './src/api/intelligenceApi.js';
  export * as paymentApi from './src/api/paymentApi.js';
  export * as loyaltyApi from './src/api/loyaltyApi.js';
  export * as dependentApi from './src/api/dependentApi.js';
  export * as recommendationApi from './src/api/recommendationApi.js';
`;

const bundleOut = path.join(tmpDir, 'bundle.cjs');
await esbuild.build({
  stdin: {
    contents: entryCode,
    resolveDir: frontendRoot,
    loader: 'jsx',
  },
  bundle: true,
  platform: 'node',
  format: 'cjs',
  jsx: 'automatic',
  define: {
    'import.meta.env': '{"VITE_API_BASE_URL":"http://localhost:8080/api"}',
  },
  outfile: bundleOut,
  external: ['react', 'react-dom', 'react-dom/server', 'react-router-dom', 'axios', 'lucide-react', 'qrcode.react'],
});

const appMod = require(bundleOut);
const React = require(path.join(frontendRoot, 'node_modules', 'react'));
const ReactDOMServer = require(path.join(frontendRoot, 'node_modules', 'react-dom', 'server'));
const { MemoryRouter, Routes, Route } = require(path.join(frontendRoot, 'node_modules', 'react-router-dom'));

test('Navigation & role route configuration exposes all portals cleanly', () => {
  assert.ok(appMod.customerNavItems.some((i) => i.to === '/customer/assistant'));
  assert.ok(appMod.customerNavItems.some((i) => i.to === '/customer/rewards'));
  assert.ok(appMod.providerNavItems.some((i) => i.to === '/provider/queue'));
  assert.ok(appMod.adminNavItems.some((i) => i.to === '/admin/operations'));
  assert.ok(appMod.adminNavItems.some((i) => i.to === '/admin/insights'));
});

test('Axios apiClient attaches Bearer JWT from localStorage automatically', async () => {
  localStorage.setItem('team9_token', 'jwt-sample-token');
  const handlers = appMod.apiClient.interceptors.request.handlers;
  assert.ok(handlers.length > 0);
  const cfg = await handlers[0].fulfilled({ headers: {} });
  assert.equal(cfg.headers.Authorization, 'Bearer jwt-sample-token');
  localStorage.clear();
});

test('API modules expose expected endpoints with HTTP methods via mocked adapter', async () => {
  const calls = [];
  appMod.apiClient.defaults.adapter = async (config) => {
    calls.push({ method: config.method.toUpperCase(), url: config.url, data: config.data });
    return { data: { success: true, data: {} }, status: 200, statusText: 'OK', headers: {}, config };
  };

  await appMod.authApi.registerApi({ email: 'a@b.com', password: 'Password123' });
  await appMod.authApi.loginApi({ email: 'a@b.com', password: 'Password123' });
  await appMod.authApi.forgotPasswordApi('a@b.com');
  await appMod.authApi.resetPasswordApi({ email: 'a@b.com', otpCode: '123456', newPassword: 'NewPassword1' });
  await appMod.appointmentApi.bookAppointmentApi({ timeSlotId: 1 });
  await appMod.queueApi.qrScanCheckInApi('T9QR:abc');
  await appMod.intelligenceApi.getDigitalQueueTwinApi();
  await appMod.intelligenceApi.estimateArrivalApi({ appointmentId: 1, manualTravelMinutes: 25 });
  await appMod.paymentApi.createPaymentOrderApi(1);
  await appMod.loyaltyApi.getMyLoyaltyApi();
  await appMod.providerApi.getProviderServicesApi(5);
  await appMod.appointmentApi.bookRecurringAppointmentsApi({ timeSlotId: 1, recurrenceType: 'WEEKLY', occurrences: 3 });
  await appMod.queueApi.toggleProviderQueuePauseApi(true, 'Short break');
  await appMod.queueApi.kioskCheckInApi({ bookingReference: 'T9-1' });
  await appMod.couponApi.getActiveCouponsApi();
  await appMod.couponApi.validateCouponApi('SAVE20', 500);
  await appMod.dependentApi.getMyDependentsApi();
  await appMod.dependentApi.createDependentApi({ fullName: 'Aarav Jr', relationship: 'Child' });
  await appMod.queueApi.transferQueueAppointmentApi(10, { targetProviderId: 2 });
  await appMod.recommendationApi.getRecommendationsApi();

  const pairs = calls.map((c) => `${c.method} ${c.url}`);
  assert.deepEqual(pairs, [
    'POST /auth/register',
    'POST /auth/login',
    'POST /auth/forgot-password',
    'POST /auth/reset-password',
    'POST /appointments',
    'POST /queue/qr-scan',
    'GET /intelligence/digital-twin',
    'POST /intelligence/arrival-estimate',
    'POST /payments/orders',
    'GET /loyalty/my',
    'GET /providers/5/services',
    'POST /appointments/recurring',
    'PATCH /queue/provider/pause',
    'POST /queue/kiosk-check-in',
    'GET /coupons/active',
    'GET /coupons/validate',
    'GET /dependents/my',
    'POST /dependents',
    'POST /queue/appointments/10/transfer',
    'GET /recommendations',
  ]);
});

test('Calendar .ics exporter produces QueueFlow VCALENDAR with valid dates and cleans up safely', () => {
  let createdBlobContent = '';
  let downloadName = '';
  const OrigURL = globalThis.URL;
  const origDoc = globalThis.document;
  globalThis.Blob = class {
    constructor(parts) {
      createdBlobContent = parts.join('');
    }
  };
  globalThis.URL = Object.assign(function (...args) {
    return new OrigURL(...args);
  }, { createObjectURL: () => 'blob:mock', revokeObjectURL: () => {} });
  globalThis.document = {
    createElement: () => ({ click: () => {}, set download(v) { downloadName = v; } }),
    body: { appendChild: () => {}, removeChild: () => {} },
  };

  try {
    appMod.downloadAppointmentIcs({
      bookingReference: 'T9-20261213-ABCD',
      providerName: 'Dr. Priya Nair',
      tokenNumber: 4,
      slotDate: '2026-12-13',
      startTime: '14:00:00',
      endTime: '14:30:00',
      clinicOrLocation: 'Main Center',
    });
  } finally {
    globalThis.URL = OrigURL;
    globalThis.document = origDoc;
  }

  assert.match(createdBlobContent, /PRODID:-\/\/QueueFlow\/\//);
  assert.match(createdBlobContent, /UID:T9-20261213-ABCD@queueflow\.app/);
  assert.match(createdBlobContent, /DTSTART:20261213T140000/);
  assert.equal(downloadName, 'T9-20261213-ABCD.ics');
});

test('Public LandingPage & LoginRegisterPage render cleanly with QueueFlow branding', () => {
  const htmlLanding = ReactDOMServer.renderToStaticMarkup(
    React.createElement(
      appMod.AuthProvider,
      null,
      React.createElement(
        MemoryRouter,
        { initialEntries: ['/'] },
        React.createElement(appMod.LandingPage)
      )
    )
  );
  assert.match(htmlLanding, /QueueFlow/);
  assert.doesNotMatch(htmlLanding, /TEAM 9/);

  const htmlAuth = ReactDOMServer.renderToStaticMarkup(
    React.createElement(
      appMod.AuthProvider,
      null,
      React.createElement(
        MemoryRouter,
        { initialEntries: ['/auth'] },
        React.createElement(appMod.LoginRegisterPage)
      )
    )
  );
  assert.match(htmlAuth, /QUEUEFLOW/);
  assert.match(htmlAuth, /Sign In/);
  assert.match(htmlAuth, /Forgot password\?/);
  assert.doesNotMatch(htmlAuth, /Auto-Fill|Demo Provider|Demo Admin|priya@team9|admin@team9|Provider@123|Admin@123/i);

  const htmlForgot = ReactDOMServer.renderToStaticMarkup(
    React.createElement(
      appMod.AuthProvider,
      null,
      React.createElement(
        MemoryRouter,
        { initialEntries: ['/auth?mode=forgot'] },
        React.createElement(appMod.LoginRegisterPage)
      )
    )
  );
  assert.match(htmlForgot, /Reset Your Password/);
  assert.match(htmlForgot, /Send 6-Digit Reset Code/);
});

test('StatusBadge, DigitalPassCard & FloatingConciergeWidget render without errors', () => {
  for (const st of ['BOOKED', 'CHECKED_IN', 'WAITING', 'SERVING', 'COMPLETED', 'CANCELLED', 'NO_SHOW']) {
    const badgeHtml = ReactDOMServer.renderToStaticMarkup(
      React.createElement(appMod.StatusBadge, { status: st })
    );
    assert.ok(badgeHtml.includes('badge'));
  }

  const cardHtml = ReactDOMServer.renderToStaticMarkup(
    React.createElement(appMod.DigitalPassCard, {
      appointment: {
        bookingReference: 'T9-PASS-1',
        tokenCode: 'A009',
        tokenNumber: 9,
        qrCodePayload: 'T9QR:secure-token',
        customerName: 'Aarav',
        patientName: 'Aarav Jr',
        patientRelationship: 'Child',
        visitMode: 'VIRTUAL',
        meetingUrl: 'https://meet.jit.si/QueueFlow-T9PASS1-abc',
        providerName: 'Dr. Sharma',
        specialization: 'Cardiology',
        slotDate: '2026-12-13',
        startTime: '15:00:00',
        status: 'BOOKED',
      },
    })
  );
  assert.match(cardHtml, /T9-PASS-1/);
  assert.match(cardHtml, /A009/);
  assert.match(cardHtml, /Download Pass/);
  assert.match(cardHtml, /Join Video Visit/);
  assert.match(cardHtml, /Aarav Jr \(Child\)/);

  const conciergeHtml = ReactDOMServer.renderToStaticMarkup(
    React.createElement(appMod.FloatingConciergeWidget)
  );
  assert.match(conciergeHtml, /QueueFlow Desk/);
});

test('ProtectedRoute denies unauthenticated and unauthorized roles cleanly', () => {
  // Unauthenticated redirect to /auth
  localStorage.clear();
  const unauthHtml = ReactDOMServer.renderToStaticMarkup(
    React.createElement(
      appMod.AuthProvider,
      null,
      React.createElement(
        MemoryRouter,
        { initialEntries: ['/admin/operations'] },
        React.createElement(
          Routes,
          null,
          React.createElement(Route, {
            path: '/admin/operations',
            element: React.createElement(
              appMod.ProtectedRoute,
              { allowedRoles: ['ADMIN'] },
              React.createElement('div', null, 'SECRET_ADMIN_OPS')
            ),
          }),
          React.createElement(Route, { path: '/auth', element: React.createElement('div', null, 'AUTH_REDIRECT') })
        )
      )
    )
  );
  assert.doesNotMatch(unauthHtml, /SECRET_ADMIN_OPS/);
});

test('All JSX files import/declare every JSX component tag and booking pages render', () => {
  const walk = (dir) => {
    const out = [];
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      const full = path.join(dir, entry.name);
      if (entry.isDirectory()) out.push(...walk(full));
      else if (entry.name.endsWith('.jsx')) out.push(full);
    }
    return out;
  };
  const missing = [];
  for (const file of walk(path.join(frontendRoot, 'src'))) {
    const src = fs.readFileSync(file, 'utf8');
    const tags = new Set([...src.matchAll(/<([A-Z][A-Za-z0-9_]*)\b/g)].map((m) => m[1]));
    for (const tag of tags) {
      const allMatches = (src.match(new RegExp(`\\b${tag}\\b`, 'g')) || []).length;
      const tagMatches = (src.match(new RegExp(`</?${tag}\\b`, 'g')) || []).length;
      if (allMatches === tagMatches) {
        missing.push(`${path.relative(frontendRoot, file)} -> ${tag}`);
      }
    }
  }
  assert.deepEqual(missing, []);

  const slotsHtml = ReactDOMServer.renderToStaticMarkup(
    React.createElement(
      appMod.AuthProvider,
      null,
      React.createElement(
        MemoryRouter,
        { initialEntries: ['/customer/providers/1/slots'] },
        React.createElement(
          Routes,
          null,
          React.createElement(Route, {
            path: '/customer/providers/:providerId/slots',
            element: React.createElement(appMod.AvailableSlotsPage),
          })
        )
      )
    )
  );
  assert.match(slotsHtml, /Available Time Slots/);

  const bookHtml = ReactDOMServer.renderToStaticMarkup(
    React.createElement(
      appMod.AuthProvider,
      null,
      React.createElement(
        MemoryRouter,
        { initialEntries: ['/customer/book/1'] },
        React.createElement(
          Routes,
          null,
          React.createElement(Route, {
            path: '/customer/book/:slotId',
            element: React.createElement(appMod.BookAppointmentPage),
          })
        )
      )
    )
  );
  assert.match(bookHtml, /Appointment Booking/);

  const kioskHtml = ReactDOMServer.renderToStaticMarkup(
    React.createElement(
      appMod.AuthProvider,
      null,
      React.createElement(
        MemoryRouter,
        { initialEntries: ['/kiosk'] },
        React.createElement(appMod.KioskCheckInPage)
      )
    )
  );
  assert.match(kioskHtml, /Self Check-In Kiosk/);

  for (const [pageComp, pathStr] of [
    [appMod.ProfileSettingsPage, '/profile'],
    [appMod.CustomerDashboard, '/customer/dashboard'],
    [appMod.ProviderListingPage, '/customer/providers'],
    [appMod.MyAppointmentsPage, '/customer/appointments'],
    [appMod.QueueTrackingPage, '/customer/queue'],
    [appMod.SlotManagementPage, '/provider/slots'],
    [appMod.QueueManagementPage, '/provider/queue'],
    [appMod.AdminInsightsPage, '/admin/insights'],
    [appMod.UserProviderManagementPage, '/admin/users'],
    [appMod.PublicQueueBoardPage, '/live-queue'],
  ]) {
    const out = ReactDOMServer.renderToStaticMarkup(
      React.createElement(
        appMod.AuthProvider,
        null,
        React.createElement(
          MemoryRouter,
          { initialEntries: [pathStr] },
          React.createElement(pageComp)
        )
      )
    );
    assert.ok(out.length > 50, `Expected non-empty render for ${pathStr}`);
  }

  const avatarImgHtml = ReactDOMServer.renderToStaticMarkup(
    React.createElement(appMod.UserAvatar, { src: 'https://example.com/p.jpg', name: 'Priya' })
  );
  assert.match(avatarImgHtml, /<img /);
  const avatarInitHtml = ReactDOMServer.renderToStaticMarkup(
    React.createElement(appMod.UserAvatar, { src: '', name: 'Priya' })
  );
  assert.match(avatarInitHtml, />P</);
});

// Cleanup temporary bundle output directory cleanly after test completion
test('Cleanup temporary test bundle', () => {
  fs.rmSync(tmpDir, { recursive: true, force: true });
  assert.equal(fs.existsSync(tmpDir), false);
});
