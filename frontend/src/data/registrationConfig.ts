/**
 * Centralized Donor Registration Configuration & Dropdown Lists.
 * Update these exports to reflect official SLIIT faculty lists or open 2027 registration.
 */

export const REGISTRATION_STATUS_CONFIG = {
  isOpen: import.meta.env.VITE_REGISTRATION_OPEN !== 'false',
  campaignYear: 2027,
  statusPill: 'Registration Opening Pending Confirmation',
  heading: '2027 Donor Registration Opens Soon',
  description:
    'The official Drops of Hope 2027 campaign date has not been confirmed yet. Submissions will open once confirmed by FCSC — SLIIT.',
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
  noticeTitle: 'Campaign Data & Privacy Notice',
  noticeBody:
    'Your submitted information is stored securely in the Drops of Hope campaign database solely for FCSC — SLIIT blood donation coordination and slot assignment. Full formal privacy terms will be published alongside the official 2027 event announcement.',
  consentLabel:
    'I understand that my details will be used strictly for Drops of Hope 2027 campaign registration and FCSC coordination, and that medical donor screening is conducted solely by qualified healthcare professionals.',
  medicalDisclaimer:
    'Note: Age, blood group, and form details do not determine medical eligibility. Final health screening is conducted on-site by qualified medical staff.',
} as const;

