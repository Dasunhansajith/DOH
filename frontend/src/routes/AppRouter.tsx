import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { PageShell } from '@/components/layout/PageShell';
import { AdminAuthProvider } from '@/features/admin/AdminAuthContext';
import { ProtectedAdminRoute } from '@/features/admin/ProtectedAdminRoute';
import { PublicEventProvider } from '@/features/public/PublicEventContext';
import { AdminCheckInHistoryPage } from '@/pages/AdminCheckInHistoryPage';
import { AdminDashboardPage } from '@/pages/AdminDashboardPage';
import { AdminDonorsPage } from '@/pages/AdminDonorsPage';
import { AdminLoginPage } from '@/pages/AdminLoginPage';
import { AdminQrScannerPage } from '@/pages/AdminQrScannerPage';
import { AdminSettingsPage } from '@/pages/AdminSettingsPage';
import { AdminTimeSlotsPage } from '@/pages/AdminTimeSlotsPage';
import { HomePage } from '@/pages/HomePage';
import { ModulePlaceholderPage } from '@/pages/ModulePlaceholderPage';
import { NotFoundPage } from '@/pages/NotFoundPage';
import { RegisterPage } from '@/pages/RegisterPage';
import { TicketRedeemPage } from '@/pages/TicketRedeemPage';
import { TicketVerifyPage } from '@/pages/TicketVerifyPage';

export function AppRouter() {
  return (
    <BrowserRouter>
      <AdminAuthProvider>
        <PublicEventProvider>
          <PageShell>
        <Routes>
          <Route path="/" element={<HomePage />} />
          <Route
            path="/about"
            element={
              <ModulePlaceholderPage
                eyebrow="Upcoming Section · About"
                title="About Drops of Hope"
                description="This section will introduce the mission, impact, and history of Drops of Hope organized by FCSC — SLIIT."
                readinessNote="About section implementation will follow in the next build step."
              />
            }
          />
          <Route
            path="/gallery"
            element={
              <ModulePlaceholderPage
                eyebrow="Future Module · Gallery"
                title="Previous Event Photo Gallery"
                description="This route will showcase verified photographs from previous Drops of Hope blood donation campaigns organized by FCSC — SLIIT."
                readinessNote="Dedicated asset folder created at public/assets/gallery. Real campaign photographs and verified edition labels will be wired here in the gallery step."
              />
            }
          />
          <Route
            path="/event-details"
            element={
              <ModulePlaceholderPage
                eyebrow="Upcoming Section · Event Details"
                title="Campaign Schedule & Venue Details"
                description="Verified campaign dates, SLIIT campus venue, donation hours, and donor eligibility guidelines will be published here."
                readinessNote="Editable placeholders are stored in src/data/campaignConfig.ts. The Event Details section will be built in an upcoming step."
              />
            }
          />
          <Route
            path="/contact"
            element={
              <ModulePlaceholderPage
                eyebrow="Upcoming Section · Contact"
                title="Contact FCSC — SLIIT"
                description="Official organizer contacts and donor support channels for Drops of Hope will be available here."
                readinessNote="Contact section and organizer channels will be implemented in a later step."
              />
            }
          />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/ticket/verify" element={<TicketVerifyPage />} />
          <Route path="/ticket/redeem" element={<TicketRedeemPage />} />
          <Route
            path="/pass"
            element={
              <ModulePlaceholderPage
                eyebrow="Future Module · Digital Pass"
                title="Digital Donor Pass & QR Code"
                description="Registered donors will view and present their scannable QR donor pass with assigned appointment time slot on campaign day."
                readinessNote="DigitalDonorPass contract is ready in src/types/campaign.ts. QR rendering and verification flow will be added in a later step."
              />
            }
          />
          <Route path="/admin/login" element={<AdminLoginPage />} />
          <Route
            path="/admin/dashboard"
            element={
              <ProtectedAdminRoute requiredAccess="LEAD_ADMIN">
                <AdminDashboardPage />
              </ProtectedAdminRoute>
            }
          />
          <Route
            path="/admin/donors"
            element={
              <ProtectedAdminRoute requiredAccess="LEAD_ADMIN">
                <AdminDonorsPage />
              </ProtectedAdminRoute>
            }
          />
          <Route
            path="/admin/slots"
            element={
              <ProtectedAdminRoute requiredAccess="LEAD_ADMIN">
                <AdminTimeSlotsPage />
              </ProtectedAdminRoute>
            }
          />
          <Route
            path="/admin/scanner"
            element={
              <ProtectedAdminRoute>
                <AdminQrScannerPage />
              </ProtectedAdminRoute>
            }
          />
          <Route
            path="/admin/check-ins"
            element={
              <ProtectedAdminRoute>
                <AdminCheckInHistoryPage />
              </ProtectedAdminRoute>
            }
          />
          <Route
            path="/admin/settings"
            element={
              <ProtectedAdminRoute requiredAccess="LEAD_ADMIN">
                <AdminSettingsPage />
              </ProtectedAdminRoute>
            }
          />
          <Route
            path="/admin"
            element={
              <ProtectedAdminRoute requiredAccess="LEAD_ADMIN">
                <Navigate to="/admin/dashboard" replace />
              </ProtectedAdminRoute>
            }
          />
          <Route
            path="/admin/*"
            element={
              <ProtectedAdminRoute requiredAccess="LEAD_ADMIN">
                <Navigate to="/admin/dashboard" replace />
              </ProtectedAdminRoute>
            }
          />
          <Route path="*" element={<NotFoundPage />} />
        </Routes>
          </PageShell>
        </PublicEventProvider>
      </AdminAuthProvider>
    </BrowserRouter>
  );
}
