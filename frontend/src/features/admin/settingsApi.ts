import {
  AdminApiError,
  fetchCsrfToken,
  getAdminApiBaseUrl,
  parseErrorResponse,
} from '@/features/admin/adminApi';
import type { GoogleSheetsStatus } from '@/features/admin/adminApi';

export interface EventSettingsView {
  editionYear: number;
  eventName: string;
  eventDate: string | null;
  startTime: string | null;
  endTime: string | null;
  venue: string | null;
  venueAddress: string | null;
  timeZone: string;
  scheduleStatus: 'DRAFT' | 'CONFIRMED' | string;
  publicContactEmail: string | null;
  publicContactPhone: string | null;
  notes: string | null;
  assignedDonorsCount: number;
  previouslyNotifiedCount: number;
  operatingHoursLocked: boolean;
  version: number;
}

export interface RegistrationSettingsView {
  registrationOpen: boolean;
  registrationDeadline: string | null;
  registrationAnnouncement: string | null;
  autoSlotAllocationEnabled: boolean;
  currentlyOpenEffective: boolean;
}

export interface ChannelJobMetrics {
  queued: number;
  pending: number;
  processing: number;
  sent: number;
  delivered: number;
  failed: number;
  deliveryDisabled: number;
  cancelled: number;
}

export interface NotificationsSettingsView {
  emailConfigured: boolean;
  emailProvider: string;
  emailFromAddress: string | null;
  emailFromName: string | null;
  emailReplyTo: string | null;
  smtpHost: string | null;
  smtpPort: number;
  smsConfigured: boolean;
  smsProvider: string;
  smsEnabled: boolean;
  smsSenderId: string | null;
  schedulerEnabled: boolean;
  reminderDaysBeforeEvent: number;
  maxRetries: number;
  emailMetrics: ChannelJobMetrics;
  smsMetrics: ChannelJobMetrics;
  emailPreviewSubject: string;
  emailPreviewBody: string;
  smsPreviewBody: string;
}

export interface SecurityProfileView {
  id: string;
  email: string;
  fullName: string;
  role: string;
  accessLevel: 'LEAD_ADMIN' | 'CHECK_IN_STAFF' | string;
  lastLoginAt: string | null;
  createdAt: string;
}

export interface StaffAccountView {
  id: string;
  email: string;
  fullName: string;
  role: string;
  accessLevel: 'LEAD_ADMIN' | 'CHECK_IN_STAFF' | string;
  active: boolean;
  lastLoginAt: string | null;
  createdAt: string;
}

export interface AuditFeedEntry {
  id: string;
  source: string;
  category: string;
  action: string;
  actorEmail: string;
  summary: string;
  occurredAt: string;
}

export interface DataAndAuditView {
  googleSheetsStatus: GoogleSheetsStatus;
  totalRegisteredDonors: number;
  totalCheckIns: number;
  recentAudits: AuditFeedEntry[];
}

export interface AdminSettingsOverview {
  eventSettings: EventSettingsView;
  registrationSettings: RegistrationSettingsView;
  notifications: NotificationsSettingsView;
  security: SecurityProfileView;
  staffAccounts: StaffAccountView[];
  dataAndAudit: DataAndAuditView;
}

export interface UpdateEventSettingsPayload {
  eventName: string;
  eventDate: string | null;
  startTime: string | null;
  endTime: string | null;
  venue: string | null;
  venueAddress: string | null;
  timeZone: string;
  publicContactEmail: string | null;
  publicContactPhone: string | null;
  notes: string | null;
}

export interface UpdateRegistrationSettingsPayload {
  registrationOpen: boolean;
  registrationDeadline: string | null;
  registrationAnnouncement: string | null;
}

export interface ChangePasswordPayload {
  currentPassword: string;
  newPassword: string;
  confirmPassword: string;
}

export interface CreateStaffAccountPayload {
  email: string;
  fullName: string;
  role: 'LEAD_ADMIN' | 'CHECK_IN_STAFF';
  temporaryPassword: string;
  active: boolean;
}

export interface UpdateStaffAccountPayload {
  fullName?: string;
  role?: 'LEAD_ADMIN' | 'CHECK_IN_STAFF';
  active?: boolean;
}

export class AdminSettingsApiError extends Error {
  readonly code: string;
  readonly status: number;

  constructor(code: string, status: number, message: string) {
    super(message);
    this.name = 'AdminSettingsApiError';
    this.code = code;
    this.status = status;
  }
}

async function handleSettingsResponse<T>(response: Response, fallbackMsg: string): Promise<T> {
  if (response.status === 401) {
    throw new AdminApiError('UNAUTHORIZED', 401, 'Your admin session has expired.');
  }
  if (!response.ok) {
    const body = await parseErrorResponse(response);
    if (response.status === 403 && body.code !== 'INVALID_CURRENT_PASSWORD') {
      throw new AdminApiError(
        'UNAUTHORIZED',
        403,
        body.message || 'Lead Admin authorization is required.',
      );
    }
    throw new AdminSettingsApiError(
      body.code || 'SETTINGS_ERROR',
      response.status,
      body.message || fallbackMsg,
    );
  }
  return (await response.json()) as T;
}

export async function fetchAdminSettingsOverview(
  signal?: AbortSignal,
): Promise<AdminSettingsOverview> {
  const baseUrl = getAdminApiBaseUrl();
  const response = await fetch(`${baseUrl}/api/admin/settings/overview`, {
    method: 'GET',
    credentials: 'include',
    cache: 'no-store',
    referrerPolicy: 'no-referrer',
    headers: { Accept: 'application/json' },
    signal,
  });
  return handleSettingsResponse<AdminSettingsOverview>(
    response,
    'Unable to load admin settings.',
  );
}

export async function updateEventSettingsApi(
  payload: UpdateEventSettingsPayload,
): Promise<AdminSettingsOverview> {
  const baseUrl = getAdminApiBaseUrl();
  const csrf = await fetchCsrfToken();
  const response = await fetch(`${baseUrl}/api/admin/settings/event`, {
    method: 'PUT',
    credentials: 'include',
    cache: 'no-store',
    referrerPolicy: 'no-referrer',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'application/json',
      ...(csrf.token ? { [csrf.headerName || 'X-XSRF-TOKEN']: csrf.token } : {}),
    },
    body: JSON.stringify(payload),
  });
  return handleSettingsResponse<AdminSettingsOverview>(
    response,
    'Failed to save event settings.',
  );
}

export async function updateRegistrationSettingsApi(
  payload: UpdateRegistrationSettingsPayload,
): Promise<AdminSettingsOverview> {
  const baseUrl = getAdminApiBaseUrl();
  const csrf = await fetchCsrfToken();
  const response = await fetch(`${baseUrl}/api/admin/settings/registration`, {
    method: 'PUT',
    credentials: 'include',
    cache: 'no-store',
    referrerPolicy: 'no-referrer',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'application/json',
      ...(csrf.token ? { [csrf.headerName || 'X-XSRF-TOKEN']: csrf.token } : {}),
    },
    body: JSON.stringify(payload),
  });
  return handleSettingsResponse<AdminSettingsOverview>(
    response,
    'Failed to update registration settings.',
  );
}

export async function changeAdminPasswordApi(payload: ChangePasswordPayload): Promise<void> {
  const baseUrl = getAdminApiBaseUrl();
  const csrf = await fetchCsrfToken();
  const response = await fetch(`${baseUrl}/api/admin/settings/security/change-password`, {
    method: 'POST',
    credentials: 'include',
    cache: 'no-store',
    referrerPolicy: 'no-referrer',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'application/json',
      ...(csrf.token ? { [csrf.headerName || 'X-XSRF-TOKEN']: csrf.token } : {}),
    },
    body: JSON.stringify(payload),
  });
  await handleSettingsResponse<{ passwordUpdated: boolean }>(
    response,
    'Unable to update password.',
  );
}

export async function createStaffAccountApi(
  payload: CreateStaffAccountPayload,
): Promise<StaffAccountView> {
  const baseUrl = getAdminApiBaseUrl();
  const csrf = await fetchCsrfToken();
  const response = await fetch(`${baseUrl}/api/admin/settings/staff`, {
    method: 'POST',
    credentials: 'include',
    cache: 'no-store',
    referrerPolicy: 'no-referrer',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'application/json',
      ...(csrf.token ? { [csrf.headerName || 'X-XSRF-TOKEN']: csrf.token } : {}),
    },
    body: JSON.stringify(payload),
  });
  return handleSettingsResponse<StaffAccountView>(
    response,
    'Failed to create staff account.',
  );
}

export async function updateStaffAccountApi(
  staffId: string,
  payload: UpdateStaffAccountPayload,
): Promise<StaffAccountView> {
  const baseUrl = getAdminApiBaseUrl();
  const csrf = await fetchCsrfToken();
  const response = await fetch(`${baseUrl}/api/admin/settings/staff/${encodeURIComponent(staffId)}`, {
    method: 'PATCH',
    credentials: 'include',
    cache: 'no-store',
    referrerPolicy: 'no-referrer',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'application/json',
      ...(csrf.token ? { [csrf.headerName || 'X-XSRF-TOKEN']: csrf.token } : {}),
    },
    body: JSON.stringify(payload),
  });
  return handleSettingsResponse<StaffAccountView>(
    response,
    'Failed to update staff account.',
  );
}
