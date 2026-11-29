/**
 * Centralized Donor Registration Configuration & Dropdown Lists.
 * Update these exports to reflect official SLIIT faculty lists or open 2027 registration.
 */

export const REGISTRATION_STATUS_CONFIG = {
  isOpen: false,
  campaignYear: 2027,
  statusPill: 'Preview Mode · Registration Not Yet Open',
  heading: '2027 Donor Registration Opens Soon',
  description:
    'The official Drops of Hope 2027 campaign date has not been confirmed yet. You may preview and validate your registration details below — final submissions remain disabled until official confirmation and backend activation.',
} as const;

export const FACULTY_OPTIONS = [
  'Faculty of Computing',
  'Faculty of Engineering',
  'Faculty of Business',
  'Faculty of Humanities & Sciences',
  'Other / Not Listed',
] as const;

export const ACADEMIC_YEAR_OPTIONS = ['Year 1', 'Year 2', 'Year 3', 'Year 4'] as const;

export const SEMESTER_OPTIONS = ['Semester 1', 'Semester 2'] as const;

export const BLOOD_GROUP_OPTIONS = [
  'A+',
  'A-',
  'B+',
  'B-',
  'AB+',
  'AB-',
  'O+',
  'O-',
  "I Don't Know",
] as const;

export const PRIVACY_CONSENT_CONFIG = {
  noticeTitle: 'Official Privacy Notice (Placeholder)',
  noticeBody:
    'Official FCSC — SLIIT donor data privacy terms will be published here once approved. No personal details entered on this preview form are saved to browser storage, cookies, or sent to any server.',
  consentLabel:
    'I understand that my details are intended strictly for Drops of Hope 2027 campaign registration and FCSC coordination once registration opens, and that donor screening is conducted solely by qualified healthcare professionals.',
  medicalDisclaimer:
    'Note: Age, blood group, and form details do not determine medical eligibility. Final health screening is conducted on-site by qualified medical staff.',
} as const;

