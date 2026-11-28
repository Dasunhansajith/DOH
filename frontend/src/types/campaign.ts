/**
 * Shared domain contracts for Drops of Hope.
 * Defined in Step 01 to ensure clean scalability for future modules
 * (gallery, donor registration, slot allocation, notifications, donor pass, admin).
 */

export type ModuleStatus = 'foundation' | 'planned';

export interface CampaignSocialLink {
  label: string;
  handle: string;
  href: string;
}

export interface EventPlaceholderDetails {
  campaignName: string;
  campaignYear: number;
  organizer: string;
  institution: string;
  organizerFullLabel: string;
  eventDateLabel: string;
  eventDateIso: string | null;
  venueLabel: string;
  timeWindowLabel: string;
  officialEmail: string | null;
  socialLinks: CampaignSocialLink[];
  contactEmailPlaceholder: string;
  contactPhonePlaceholder: string;
  editionNote: string;
}

export interface RoadmapModule {
  id: string;
  title: string;
  route: string;
  summary: string;
  status: ModuleStatus;
  phaseHint: string;
}

export interface GalleryPhotoItem {
  id: string;
  src: string;
  alt: string;
  captionPlaceholder: string;
  editionPlaceholder: string;
}

export type BloodGroup = 'A+' | 'A-' | 'B+' | 'B-' | 'AB+' | 'AB-' | 'O+' | 'O-';

export interface AppointmentSlot {
  id: string;
  label: string;
  startTime: string;
  endTime: string;
  capacity: number;
  remaining: number;
}

export interface DonorRegistrationDraft {
  fullName: string;
  studentOrStaffId?: string;
  email: string;
  phone: string;
  bloodGroup?: BloodGroup;
  preferredWindow?: string;
}

export interface DigitalDonorPass {
  passCode: string;
  donorName: string;
  assignedSlot: AppointmentSlot;
  qrPayload: string;
  issuedAt: string;
}

