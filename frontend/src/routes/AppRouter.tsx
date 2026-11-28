import { BrowserRouter, Route, Routes } from 'react-router-dom';
import { PageShell } from '@/components/layout/PageShell';
import { HomePage } from '@/pages/HomePage';
import { ModulePlaceholderPage } from '@/pages/ModulePlaceholderPage';
import { NotFoundPage } from '@/pages/NotFoundPage';

export function AppRouter() {
  return (
    <BrowserRouter>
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
          <Route
            path="/register"
            element={
              <ModulePlaceholderPage
                eyebrow="Future Module · Registration & Slots"
                title="Donor Registration & Time Slot Allocation"
                description="Prospective donors will register here, receive automatic appointment time slot allocation, and trigger email and SMS confirmations."
                readinessNote="Domain types (DonorRegistrationDraft, AppointmentSlot) are prepared in src/types/campaign.ts. Registration logic and notifications will be built in upcoming steps."
              />
            }
          />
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
          <Route
            path="/admin"
            element={
              <ModulePlaceholderPage
                eyebrow="Future Module · Admin"
                title="Campaign Admin Dashboard"
                description="FCSC organizers will monitor slot allocations, donor check-ins, and campaign operations from this protected dashboard."
                readinessNote="Dashboard layout, authentication, and backend endpoints are intentionally deferred until later implementation steps."
              />
            }
          />
          <Route path="*" element={<NotFoundPage />} />
        </Routes>
      </PageShell>
    </BrowserRouter>
  );
}
