import type {
  DonorRegistrationErrors,
  DonorRegistrationField,
  DonorRegistrationFormValues,
} from '@/features/registration/registrationValidation';

export type BackendRegistrationStatus =
  | 'CONFIRMED'
  | 'PENDING_SLOT'
  | 'WAITLISTED'
  | 'CANCELLED'
  | 'CHECKED_IN'
  | 'DELETED';

export type BackendTicketStatus = 'ISSUED' | 'CHECKED_IN' | 'REVOKED' | 'EXPIRED';

export interface AssignedTimeSlotSummary {
  slotId: string;
  slotLabel: string | null;
  startTime: string;
  endTime: string;
}

export interface DonorRegistrationApiResponse {
  registrationId: string;
  registrationStatus: BackendRegistrationStatus;
  assignedTimeSlot: AssignedTimeSlotSummary | null;
  confirmationMessage: string;
  ticketId: string;
  ticketStatus: BackendTicketStatus;
  qrCodeDataUrl: string;
  eventDate: string | null;
  venue: string | null;
  venueAddress: string | null;
  eventTimeZone: string | null;
}

export interface DonorRegistrationApiPayload {
  fullName: string;
  email: string;
  phone: string;
  dateOfBirth: string;
  bloodGroup: string | null;
  isSliitStudent: boolean;
  itNumber: string | null;
  faculty: string | null;
  academicYear: string | null;
  semester: string | null;
  consentAccepted: boolean;
}

interface BackendErrorResponse {
  status?: number;
  code?: string;
  message?: string;
  fieldErrors?: Record<string, string>;
}

const BLOOD_GROUP_TO_ENUM: Record<string, string> = {
  'A+': 'A_POS',
  'A-': 'A_NEG',
  'B+': 'B_POS',
  'B-': 'B_NEG',
  'AB+': 'AB_POS',
  'AB-': 'AB_NEG',
  'O+': 'O_POS',
  'O-': 'O_NEG',
  "I Don't Know": 'UNKNOWN',
};

const FACULTY_TO_ENUM: Record<string, string> = {
  'Faculty of Computing': 'FACULTY_OF_COMPUTING',
  'Faculty of Engineering': 'FACULTY_OF_ENGINEERING',
  'Faculty of Business': 'FACULTY_OF_BUSINESS',
  'Faculty of Humanities & Sciences': 'FACULTY_OF_HUMANITIES_AND_SCIENCES',
  CAHM: 'CAHM',
  'Other / Not Listed': 'OTHER',
};

const ACADEMIC_YEAR_TO_ENUM: Record<string, string> = {
  'Year 1': 'YEAR_1',
  'Year 2': 'YEAR_2',
  'Year 3': 'YEAR_3',
  'Year 4': 'YEAR_4',
};

const SEMESTER_TO_ENUM: Record<string, string> = {
  'Semester 1': 'SEMESTER_1',
  'Semester 2': 'SEMESTER_2',
};

const BACKEND_TO_UI_FIELD: Record<string, DonorRegistrationField> = {
  fullName: 'fullName',
  email: 'email',
  phone: 'phone',
  dateOfBirth: 'dateOfBirth',
  bloodGroup: 'bloodGroup',
  itNumber: 'studentId',
  faculty: 'faculty',
  academicYear: 'academicYear',
  semester: 'semester',
  consentAccepted: 'consentAccepted',
};

export class RegistrationSubmissionError extends Error {
  readonly status: number;
  readonly code: string;
  readonly fieldErrors: DonorRegistrationErrors;

  constructor(
    status: number,
    code: string,
    message: string,
    fieldErrors: DonorRegistrationErrors = {},
  ) {
    super(message);
    this.name = 'RegistrationSubmissionError';
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

function isLoopbackHost(hostname: string): boolean {
  return hostname === 'localhost' || hostname === '127.0.0.1' || hostname === '[::1]';
}

export function getApiBaseUrl(): string {
  const configured = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8081')
    .trim()
    .replace(/\/+$/, '');
  const parsed = new URL(
    configured,
    typeof window !== 'undefined' ? window.location.origin : 'https://localhost',
  );
  if (import.meta.env.PROD && parsed.protocol !== 'https:' && !isLoopbackHost(parsed.hostname)) {
    throw new RegistrationSubmissionError(
      0,
      'INSECURE_TRANSPORT',
      'Secure HTTPS connection is required for donor registration in production.',
    );
  }
  return parsed.toString().replace(/\/+$/, '');
}

function resolveDateOfBirthIso(values: DonorRegistrationFormValues): string {
  if (values.ageOrDobMode === 'dob') {
    return values.dateOfBirth;
  }

  const parsedAge = Number.parseInt(values.age.trim(), 10);
  const now = new Date();
  const birthYear = Number.isFinite(parsedAge) && parsedAge >= 1 ? now.getFullYear() - parsedAge : now.getFullYear() - 18;
  return `${String(birthYear).padStart(4, '0')}-01-01`;
}

export function mapFormValuesToPayload(
  values: DonorRegistrationFormValues,
): DonorRegistrationApiPayload {
  const trimmedIt = values.studentId.trim();
  return {
    fullName: values.fullName.trim().replace(/\s+/g, ' '),
    email: values.email.trim(),
    phone: values.phone.trim(),
    dateOfBirth: resolveDateOfBirthIso(values),
    bloodGroup: values.bloodGroup ? (BLOOD_GROUP_TO_ENUM[values.bloodGroup] ?? null) : null,
    isSliitStudent: values.isStudentRegistrant,
    itNumber: trimmedIt ? trimmedIt : null,
    faculty: values.faculty ? (FACULTY_TO_ENUM[values.faculty] ?? null) : null,
    academicYear: values.academicYear ? (ACADEMIC_YEAR_TO_ENUM[values.academicYear] ?? null) : null,
    semester: values.semester ? (SEMESTER_TO_ENUM[values.semester] ?? null) : null,
    consentAccepted: values.consentAccepted,
  };
}

function mapFriendlyErrorMessage(status: number, payload: BackendErrorResponse | null): string {
  const serverMsg = payload?.message?.trim();
  switch (status) {
    case 400:
      return serverMsg || 'Please review the highlighted fields and try again.';
    case 404:
      return serverMsg || 'Campaign registration is not currently configured. Please check back later.';
    case 409:
      if (payload?.code === 'DUPLICATE_REGISTRATION') {
        return 'This email address is already registered for Drops of Hope 2027.';
      }
      if (payload?.code === 'NO_AVAILABLE_SLOTS') {
        return 'All currently configured time slots are full. Please check back soon.';
      }
      return serverMsg || 'This registration conflicts with an existing record or slot limit.';
    case 422:
      return serverMsg || 'Registration cannot be processed under the current campaign status.';
    default:
      return 'Something went wrong on our server. Please try again in a moment.';
  }
}

export async function submitDonorRegistration(
  values: DonorRegistrationFormValues,
): Promise<DonorRegistrationApiResponse> {
  const payload = mapFormValuesToPayload(values);
  const endpoint = `${getApiBaseUrl()}/api/registrations`;

  let response: Response;
  try {
    response = await fetch(endpoint, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json',
      },
      body: JSON.stringify(payload),
    });
  } catch {
    throw new RegistrationSubmissionError(
      0,
      'NETWORK_ERROR',
      'Unable to reach the registration server. Please check your connection or confirm the backend is running.',
    );
  }

  let parsedBody: unknown = null;
  try {
    parsedBody = await response.json();
  } catch {
    parsedBody = null;
  }

  if (!response.ok) {
    const errorPayload =
      parsedBody && typeof parsedBody === 'object' ? (parsedBody as BackendErrorResponse) : null;
    const mappedFieldErrors: DonorRegistrationErrors = {};
    if (errorPayload?.fieldErrors) {
      for (const [key, msg] of Object.entries(errorPayload.fieldErrors)) {
        const uiField =
          key === 'dateOfBirth' && values.ageOrDobMode === 'age'
            ? 'age'
            : BACKEND_TO_UI_FIELD[key];
        if (uiField && msg) {
          mappedFieldErrors[uiField] = msg;
        }
      }
    }
    throw new RegistrationSubmissionError(
      response.status,
      errorPayload?.code || `HTTP_${response.status}`,
      mapFriendlyErrorMessage(response.status, errorPayload),
      mappedFieldErrors,
    );
  }

  return parsedBody as DonorRegistrationApiResponse;
}
