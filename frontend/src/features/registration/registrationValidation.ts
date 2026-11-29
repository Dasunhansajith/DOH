import {
  ACADEMIC_YEAR_OPTIONS,
  BLOOD_GROUP_OPTIONS,
  FACULTY_OPTIONS,
  SEMESTER_OPTIONS,
} from '@/data/registrationConfig';

export type AgeOrDobMode = 'dob' | 'age';

export interface DonorRegistrationFormValues {
  fullName: string;
  email: string;
  phone: string;
  ageOrDobMode: AgeOrDobMode;
  dateOfBirth: string;
  age: string;
  bloodGroup: string;
  isStudentRegistrant: boolean;
  studentId: string;
  faculty: string;
  academicYear: string;
  semester: string;
  consentAccepted: boolean;
}

export type DonorRegistrationField = keyof DonorRegistrationFormValues;

export type DonorRegistrationErrors = Partial<Record<DonorRegistrationField, string>>;

export const INITIAL_REGISTRATION_VALUES: DonorRegistrationFormValues = {
  fullName: '',
  email: '',
  phone: '',
  ageOrDobMode: 'dob',
  dateOfBirth: '',
  age: '',
  bloodGroup: '',
  isStudentRegistrant: true,
  studentId: '',
  faculty: '',
  academicYear: '',
  semester: '',
  consentAccepted: false,
};

const EMAIL_PATTERN = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;

/**
 * Accepts valid Sri Lankan mobile/landline formats:
 * - Local 10 digits: 07XXXXXXXX, 011XXXXXXX, etc.
 * - International: +947XXXXXXXX or 947XXXXXXXX (with optional spaces/hyphens)
 */
const SRI_LANKAN_PHONE_PATTERN = /^(?:0[1-9]\d{8}|(?:\+?94|0094)[1-9]\d{8})$/;

const VALID_FACULTIES = new Set<string>(FACULTY_OPTIONS);
const VALID_YEARS = new Set<string>(ACADEMIC_YEAR_OPTIONS);
const VALID_SEMESTERS = new Set<string>(SEMESTER_OPTIONS);
const VALID_BLOOD_GROUPS = new Set<string>(BLOOD_GROUP_OPTIONS);

function isValidPastDate(isoDate: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(isoDate)) return false;
  const parsed = new Date(`${isoDate}T00:00:00Z`);
  if (Number.isNaN(parsed.getTime())) return false;

  const [y, m, d] = isoDate.split('-').map(Number);
  if (
    parsed.getUTCFullYear() !== y ||
    parsed.getUTCMonth() + 1 !== m ||
    parsed.getUTCDate() !== d
  ) {
    return false;
  }

  const today = new Date();
  const todayUtc = Date.UTC(today.getFullYear(), today.getMonth(), today.getDate());
  const minUtc = Date.UTC(1900, 0, 1);

  // Strictly before today (matches backend @Past validation)
  return parsed.getTime() >= minUtc && parsed.getTime() < todayUtc;
}

/**
 * Validates a single field cleanly without inferring medical eligibility.
 */
export function validateRegistrationField(
  field: DonorRegistrationField,
  values: DonorRegistrationFormValues,
): string | undefined {
  switch (field) {
    case 'fullName': {
      const trimmed = values.fullName.trim();
      if (!trimmed) return 'Please enter your full name.';
      if (trimmed.length < 2) return 'Full name must be at least 2 characters.';
      return undefined;
    }

    case 'email': {
      const trimmed = values.email.trim();
      if (!trimmed) return 'Please enter your email address.';
      if (!EMAIL_PATTERN.test(trimmed)) {
        return 'Please enter a valid email address (e.g. name@example.com).';
      }
      return undefined;
    }

    case 'phone': {
      const normalized = values.phone.replace(/[\s\-()]/g, '');
      if (!normalized) return 'Please enter your Sri Lankan contact number.';
      if (!SRI_LANKAN_PHONE_PATTERN.test(normalized)) {
        return 'Enter a valid Sri Lankan number (e.g. 077 123 4567 or +94 77 123 4567).';
      }
      return undefined;
    }

    case 'dateOfBirth': {
      if (values.ageOrDobMode !== 'dob') return undefined;
      if (!values.dateOfBirth) return 'Please provide your date of birth.';
      if (!isValidPastDate(values.dateOfBirth)) {
        return 'Please enter a valid past date of birth.';
      }
      return undefined;
    }

    case 'age': {
      if (values.ageOrDobMode !== 'age') return undefined;
      const trimmed = values.age.trim();
      if (!trimmed) return 'Please enter your age.';
      const numericAge = Number(trimmed);
      if (!Number.isInteger(numericAge) || numericAge < 1 || numericAge > 120) {
        return 'Please enter a valid age between 1 and 120.';
      }
      return undefined;
    }

    case 'bloodGroup': {
      if (!values.bloodGroup) return undefined;
      if (!VALID_BLOOD_GROUPS.has(values.bloodGroup)) {
        return 'Please select a valid blood group option.';
      }
      return undefined;
    }

    case 'studentId': {
      const trimmed = values.studentId.trim();
      if (!values.isStudentRegistrant) {
        if (trimmed && (trimmed.length < 4 || !/^[A-Za-z0-9/-]+$/.test(trimmed))) {
          return 'Please enter a valid Student ID format.';
        }
        return undefined;
      }
      if (!trimmed) return 'IT Number / Student ID is required for student registrants.';
      if (trimmed.length < 4 || !/^[A-Za-z0-9/-]+$/.test(trimmed)) {
        return 'Please enter a valid university Student ID (e.g. IT23123456).';
      }
      return undefined;
    }

    case 'faculty': {
      if (!values.faculty) {
        return values.isStudentRegistrant ? 'Please select your faculty.' : undefined;
      }
      if (!VALID_FACULTIES.has(values.faculty)) {
        return 'Please select a valid faculty.';
      }
      return undefined;
    }

    case 'academicYear': {
      if (!values.academicYear) {
        return values.isStudentRegistrant ? 'Please select your academic year.' : undefined;
      }
      if (!VALID_YEARS.has(values.academicYear)) {
        return 'Please select a valid academic year.';
      }
      return undefined;
    }

    case 'semester': {
      if (!values.semester) {
        return values.isStudentRegistrant ? 'Please select your current semester.' : undefined;
      }
      if (!VALID_SEMESTERS.has(values.semester)) {
        return 'Please select a valid semester.';
      }
      return undefined;
    }

    case 'consentAccepted': {
      if (!values.consentAccepted) {
        return 'Please review and accept the campaign coordination notice to continue.';
      }
      return undefined;
    }

    default:
      return undefined;
  }
}

export function validateRegistrationForm(
  values: DonorRegistrationFormValues,
): DonorRegistrationErrors {
  const fieldsToCheck: DonorRegistrationField[] = [
    'fullName',
    'email',
    'phone',
    values.ageOrDobMode === 'dob' ? 'dateOfBirth' : 'age',
    'bloodGroup',
    'studentId',
    'faculty',
    'academicYear',
    'semester',
    'consentAccepted',
  ];

  const errors: DonorRegistrationErrors = {};
  for (const field of fieldsToCheck) {
    const err = validateRegistrationField(field, values);
    if (err) errors[field] = err;
  }
  return errors;
}

