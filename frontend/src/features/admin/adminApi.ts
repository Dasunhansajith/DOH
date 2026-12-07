import type {
  BackendRegistrationStatus,
  BackendTicketStatus,
} from '@/features/registration/registrationApi';

export interface AdminProfile {
  id: string;
  email: string;
  fullName: string;
  role: string;
  accessLevel?: 'LEAD_ADMIN' | 'CHECK_IN_STAFF' | string;
  lastLoginAt: string | null;
}

export function isLeadAdminRole(admin: AdminProfile | null | undefined): boolean {
  if (!admin) return false;
  const candidate = (admin.accessLevel || admin.role || '').trim().toUpperCase();
  return (
    candidate === 'LEAD_ADMIN' ||
    candidate === 'ROLE_ADMIN' ||
    candidate === 'ROLE_LEAD_ADMIN'
  );
}

export function isCheckInStaffRole(admin: AdminProfile | null | undefined): boolean {
  if (!admin) return false;
  const candidate = (admin.accessLevel || admin.role || '').trim().toUpperCase();
  return candidate === 'CHECK_IN_STAFF' || candidate === 'ROLE_CHECK_IN_STAFF';
}

export interface SlotCheckInBreakdownItem {
  slotId: string;
  slotLabel: string | null;
  startTime: string;
  endTime: string;
  capacity: number;
  assignedCount: number;
  checkedInCount: number;
}

export interface RecentCheckInItem {
  checkInId: string;
  registrationReference: string;
  ticketReference: string;
  donorName: string;
  slotLabel: string | null;
  checkedInAt: string;
  checkedInByName: string | null;
  checkedInByEmail: string;
  checkInMethod: 'QR_SCAN' | 'MANUAL_ENTRY';
}

export interface AdminDashboardOverview {
  editionYear: number;
  eventName: string;
  eventDate: string | null;
  startTime: string | null;
  endTime: string | null;
  venue: string | null;
  registrationOpen: boolean;
  autoSlotAllocationEnabled: boolean;
  notes: string | null;
  totalRegisteredDonors: number;
  checkedInDonors: number;
  awaitingCheckInDonors: number;
  pendingSlotDonors: number;
  confirmedDonors: number;
  waitlistedDonors: number;
  cancelledDonors: number;
  checkInDataAvailable: boolean;
  activeTimeSlotCount: number;
  totalSlotCapacity: number;
  totalSlotAllocated: number;
  slotCheckInBreakdown: SlotCheckInBreakdownItem[];
  recentCheckIns: RecentCheckInItem[];
}

export interface RecentDonorRegistrationItem {
  registrationId: string;
  registrationReference: string;
  donorName: string;
  registeredAt: string;
  registrationStatus: BackendRegistrationStatus;
  slotAssignmentStatus: 'ASSIGNED' | 'PENDING' | 'WAITLISTED' | 'CANCELLED';
  assignedSlotLabel: string | null;
  assignedSlotStartTime: string | null;
  assignedSlotEndTime: string | null;
  checkInStatus: 'CHECKED_IN' | 'NOT_CHECKED_IN' | 'REVOKED' | 'EXPIRED' | 'NO_TICKET' | 'CANCELLED';
  checkedInAt: string | null;
}

export interface AdminRecentRegistrationsPage {
  items: RecentDonorRegistrationItem[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export interface AdminDonorListItem {
  registrationId: string;
  registrationReference: string;
  donorName: string;
  itNumber: string | null;
  registeredAt: string;
  registrationStatus: BackendRegistrationStatus;
  slotAssignmentStatus: 'ASSIGNED' | 'PENDING' | 'WAITLISTED' | 'CANCELLED';
  assignedSlotLabel: string | null;
  assignedSlotStartTime: string | null;
  assignedSlotEndTime: string | null;
  qrTicketReference: string | null;
  qrTicketStatus: BackendTicketStatus | null;
  checkInStatus: 'CHECKED_IN' | 'NOT_CHECKED_IN' | 'REVOKED' | 'EXPIRED' | 'NO_TICKET' | 'CANCELLED';
  checkedInAt: string | null;
}

export interface AdminDonorListPage {
  items: AdminDonorListItem[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export interface SlotAuditEntry {
  auditId: string;
  previousSlotId: string | null;
  previousSlotLabel: string | null;
  newSlotId: string;
  newSlotLabel: string | null;
  adminEmail: string | null;
  reason: string | null;
  appointmentVersion: number;
  changedAt: string;
}

export interface AdminDonorDetail {
  registrationId: string;
  registrationReference: string;
  fullName: string;
  email: string;
  phone: string;
  dateOfBirth: string;
  bloodGroup: string | null;
  sliitStudent: boolean;
  itNumber: string | null;
  faculty: string | null;
  academicYear: string | null;
  semester: string | null;
  registrationStatus: BackendRegistrationStatus;
  slotAssignmentStatus: 'ASSIGNED' | 'PENDING' | 'WAITLISTED' | 'CANCELLED';
  assignedSlotId: string | null;
  assignedSlotLabel: string | null;
  assignedSlotStartTime: string | null;
  assignedSlotEndTime: string | null;
  eventDate: string | null;
  eventVenue: string | null;
  appointmentVersion: number;
  previouslyNotified: boolean;
  pendingUpdatedNotification: boolean;
  qrTicketReference: string | null;
  qrTicketStatus: BackendTicketStatus | null;
  qrTicketIssuedAt: string | null;
  checkInStatus: string;
  checkedInAt: string | null;
  registeredAt: string;
  slotChangeHistory: SlotAuditEntry[];
}

export interface AdminDonorFilterParams {
  search?: string;
  registrationStatus?: BackendRegistrationStatus | '';
  slotStatus?: string;
  checkInStatus?: string;
}

export interface GoogleSheetsStatus {
  enabled: boolean;
  configured: boolean;
  spreadsheetConfigured: boolean;
  credentialsConfigured: boolean;
  worksheetName: string;
  message: string;
}

export interface GoogleSheetsExportResult {
  exportedCount: number;
  insertedCount: number;
  updatedCount: number;
  worksheetName: string;
  syncedAt: string;
  message: string;
}

export interface AdminDeleteDonorResult {
  registrationId: string;
  registrationReference: string;
  donorName: string;
  previousStatus: BackendRegistrationStatus;
  currentStatus: BackendRegistrationStatus;
  deletedAt: string;
  deletedByEmail: string;
  ticketInvalidated: boolean;
  invalidatedTicketReference: string | null;
  slotSeatReleased: boolean;
  releasedSlotId: string | null;
  releasedSlotLabel: string | null;
  cancelledNotificationsCount: number;
  auditId: string;
  message: string;
}

export class AdminDeleteDonorError extends Error {
  readonly code: string;
  readonly status: number;
  readonly retryAfterSeconds: number | null;

  constructor(
    code: string,
    status: number,
    message: string,
    retryAfterSeconds: number | null = null,
  ) {
    super(message);
    this.name = 'AdminDeleteDonorError';
    this.code = code;
    this.status = status;
    this.retryAfterSeconds = retryAfterSeconds;
  }
}

export type AdminApiErrorCode =
  | 'UNAUTHORIZED'
  | 'FORBIDDEN'
  | 'INVALID_CREDENTIALS'
  | 'RATE_LIMITED'
  | 'NETWORK';

export class AdminApiError extends Error {
  readonly code: AdminApiErrorCode;
  readonly status: number;

  constructor(code: AdminApiErrorCode, status: number, message: string) {
    super(message);
    this.name = 'AdminApiError';
    this.code = code;
    this.status = status;
  }
}

interface CsrfTokenResponse {
  token: string;
  headerName: string;
  parameterName: string;
}

function isLoopbackHost(hostname: string): boolean {
  return hostname === 'localhost' || hostname === '127.0.0.1' || hostname === '[::1]';
}

export function getAdminApiBaseUrl(): string {
  const configured = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8081')
    .trim()
    .replace(/\/+$/, '');
  const parsed = new URL(
    configured,
    typeof window !== 'undefined' ? window.location.origin : 'https://localhost',
  );

  if (import.meta.env.PROD && parsed.protocol !== 'https:' && !isLoopbackHost(parsed.hostname)) {
    throw new AdminApiError(
      'NETWORK',
      0,
      'Secure HTTPS connection is required for admin access in production.',
    );
  }

  return parsed.toString().replace(/\/+$/, '');
}

export async function fetchCsrfToken(): Promise<CsrfTokenResponse> {
  const baseUrl = getAdminApiBaseUrl();
  const response = await fetch(`${baseUrl}/api/admin/auth/csrf`, {
    method: 'GET',
    credentials: 'include',
    cache: 'no-store',
    referrerPolicy: 'no-referrer',
    headers: { Accept: 'application/json' },
  });
  if (!response.ok) {
    throw new AdminApiError(
      'NETWORK',
      response.status,
      'Unable to initialize secure admin session.',
    );
  }
  return (await response.json()) as CsrfTokenResponse;
}

export async function parseErrorResponse(
  response: Response,
): Promise<{ code?: string; message?: string }> {
  try {
    return (await response.json()) as { code?: string; message?: string };
  } catch {
    return {};
  }
}

export async function loginAdmin(email: string, password: string): Promise<AdminProfile> {
  const baseUrl = getAdminApiBaseUrl();
  let csrf: CsrfTokenResponse;
  try {
    csrf = await fetchCsrfToken();
  } catch (err) {
    if (err instanceof AdminApiError) throw err;
    throw new AdminApiError(
      'NETWORK',
      0,
      'Could not reach the authentication server. Please verify the backend is running.',
    );
  }

  let response: Response;
  try {
    response = await fetch(`${baseUrl}/api/admin/auth/login`, {
      method: 'POST',
      credentials: 'include',
      cache: 'no-store',
      referrerPolicy: 'no-referrer',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json',
        ...(csrf.token ? { [csrf.headerName || 'X-XSRF-TOKEN']: csrf.token } : {}),
      },
      body: JSON.stringify({ email, password }),
    });
  } catch {
    throw new AdminApiError(
      'NETWORK',
      0,
      'Network error while signing in. Please try again.',
    );
  }

  if (!response.ok) {
    const body = await parseErrorResponse(response);
    if (response.status === 429) {
      throw new AdminApiError(
        'RATE_LIMITED',
        429,
        body.message || 'Too many login attempts. Please wait a minute before trying again.',
      );
    }
    if (response.status === 401 || response.status === 400) {
      throw new AdminApiError(
        'INVALID_CREDENTIALS',
        response.status,
        body.message || 'Invalid email address or password.',
      );
    }
    if (response.status === 403) {
      throw new AdminApiError(
        'FORBIDDEN',
        403,
        body.message ||
          'Security verification (CSRF or session cookie) was blocked. Please ensure browser cookies are enabled for this site and try again.',
      );
    }
    throw new AdminApiError(
      'NETWORK',
      response.status,
      body.message || 'Unable to sign in right now. Please try again.',
    );
  }

  return (await response.json()) as AdminProfile;
}

export async function fetchCurrentAdminSession(signal?: AbortSignal): Promise<AdminProfile | null> {
  const baseUrl = getAdminApiBaseUrl();
  let response: Response;
  try {
    response = await fetch(`${baseUrl}/api/admin/auth/me`, {
      method: 'GET',
      credentials: 'include',
      cache: 'no-store',
      referrerPolicy: 'no-referrer',
      headers: { Accept: 'application/json' },
      signal,
    });
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') {
      throw err;
    }
    throw new AdminApiError(
      'NETWORK',
      0,
      'Unable to reach the admin authentication service.',
    );
  }

  if (response.status === 401 || response.status === 403) {
    return null;
  }

  if (!response.ok) {
    throw new AdminApiError(
      'NETWORK',
      response.status,
      'Unexpected error verifying admin session.',
    );
  }

  return (await response.json()) as AdminProfile;
}

export async function logoutAdmin(): Promise<void> {
  const baseUrl = getAdminApiBaseUrl();
  try {
    const csrf = await fetchCsrfToken();
    await fetch(`${baseUrl}/api/admin/auth/logout`, {
      method: 'POST',
      credentials: 'include',
      cache: 'no-store',
      referrerPolicy: 'no-referrer',
      headers: {
        Accept: 'application/json',
        ...(csrf.token ? { [csrf.headerName || 'X-XSRF-TOKEN']: csrf.token } : {}),
      },
    });
  } catch {
    // Clear local auth state even if network drops during logout.
  }
}

export async function fetchAdminDashboardOverview(
  signal?: AbortSignal,
): Promise<AdminDashboardOverview> {
  const baseUrl = getAdminApiBaseUrl();
  let response: Response;
  try {
    response = await fetch(`${baseUrl}/api/admin/dashboard/overview`, {
      method: 'GET',
      credentials: 'include',
      cache: 'no-store',
      referrerPolicy: 'no-referrer',
      headers: { Accept: 'application/json' },
      signal,
    });
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') {
      throw err;
    }
    throw new AdminApiError('NETWORK', 0, 'Unable to load dashboard overview metrics.');
  }

  if (response.status === 401 || response.status === 403) {
    throw new AdminApiError('UNAUTHORIZED', response.status, 'Your admin session has expired.');
  }
  if (!response.ok) {
    const body = await parseErrorResponse(response);
    throw new AdminApiError(
      'NETWORK',
      response.status,
      body.message || 'Failed to load campaign overview.',
    );
  }
  return (await response.json()) as AdminDashboardOverview;
}

export async function fetchAdminRecentRegistrations(
  page = 0,
  size = 10,
  signal?: AbortSignal,
): Promise<AdminRecentRegistrationsPage> {
  const baseUrl = getAdminApiBaseUrl();
  let response: Response;
  try {
    response = await fetch(
      `${baseUrl}/api/admin/dashboard/recent-registrations?page=${page}&size=${size}`,
      {
        method: 'GET',
        credentials: 'include',
        cache: 'no-store',
        referrerPolicy: 'no-referrer',
        headers: { Accept: 'application/json' },
        signal,
      },
    );
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') {
      throw err;
    }
    throw new AdminApiError('NETWORK', 0, 'Unable to load recent registrations.');
  }

  if (response.status === 401 || response.status === 403) {
    throw new AdminApiError('UNAUTHORIZED', response.status, 'Your admin session has expired.');
  }
  if (!response.ok) {
    const body = await parseErrorResponse(response);
    throw new AdminApiError(
      'NETWORK',
      response.status,
      body.message || 'Failed to load recent donor registrations.',
    );
  }
  return (await response.json()) as AdminRecentRegistrationsPage;
}

function buildDonorFilterQuery(filters: AdminDonorFilterParams): URLSearchParams {
  const params = new URLSearchParams();
  if (filters.search?.trim()) {
    params.set('search', filters.search.trim());
  }
  if (filters.registrationStatus) {
    params.set('registrationStatus', filters.registrationStatus);
  }
  if (filters.slotStatus) {
    params.set('slotStatus', filters.slotStatus);
  }
  if (filters.checkInStatus) {
    params.set('checkInStatus', filters.checkInStatus);
  }
  return params;
}

export async function fetchAdminDonors(
  filters: AdminDonorFilterParams,
  page = 0,
  size = 15,
  signal?: AbortSignal,
): Promise<AdminDonorListPage> {
  const baseUrl = getAdminApiBaseUrl();
  const params = buildDonorFilterQuery(filters);
  params.set('page', String(page));
  params.set('size', String(size));

  let response: Response;
  try {
    response = await fetch(`${baseUrl}/api/admin/donors?${params.toString()}`, {
      method: 'GET',
      credentials: 'include',
      cache: 'no-store',
      referrerPolicy: 'no-referrer',
      headers: { Accept: 'application/json' },
      signal,
    });
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') throw err;
    throw new AdminApiError('NETWORK', 0, 'Unable to load donor registrations.');
  }

  if (response.status === 401 || response.status === 403) {
    throw new AdminApiError('UNAUTHORIZED', response.status, 'Your admin session has expired.');
  }
  if (!response.ok) {
    const body = await parseErrorResponse(response);
    throw new AdminApiError('NETWORK', response.status, body.message || 'Failed to load donors.');
  }
  return (await response.json()) as AdminDonorListPage;
}

export async function fetchAdminDonorDetail(
  registrationId: string,
  signal?: AbortSignal,
): Promise<AdminDonorDetail> {
  const baseUrl = getAdminApiBaseUrl();
  let response: Response;
  try {
    response = await fetch(`${baseUrl}/api/admin/donors/${encodeURIComponent(registrationId)}`, {
      method: 'GET',
      credentials: 'include',
      cache: 'no-store',
      referrerPolicy: 'no-referrer',
      headers: { Accept: 'application/json' },
      signal,
    });
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') throw err;
    throw new AdminApiError('NETWORK', 0, 'Unable to load donor record details.');
  }

  if (response.status === 401 || response.status === 403) {
    throw new AdminApiError('UNAUTHORIZED', response.status, 'Your admin session has expired.');
  }
  if (!response.ok) {
    const body = await parseErrorResponse(response);
    throw new AdminApiError(
      'NETWORK',
      response.status,
      body.message || 'Failed to load donor details.',
    );
  }
  return (await response.json()) as AdminDonorDetail;
}

export async function downloadDonorsExcel(filters: AdminDonorFilterParams): Promise<void> {
  const baseUrl = getAdminApiBaseUrl();
  const params = buildDonorFilterQuery(filters);
  const query = params.toString();

  let response: Response;
  try {
    response = await fetch(
      `${baseUrl}/api/admin/donors/export/excel${query ? `?${query}` : ''}`,
      {
        method: 'GET',
        credentials: 'include',
        cache: 'no-store',
        referrerPolicy: 'no-referrer',
      },
    );
  } catch {
    throw new AdminApiError('NETWORK', 0, 'Network error while downloading Excel export.');
  }

  if (response.status === 401 || response.status === 403) {
    throw new AdminApiError('UNAUTHORIZED', response.status, 'Your admin session has expired.');
  }
  if (!response.ok) {
    const body = await parseErrorResponse(response);
    throw new AdminApiError(
      'NETWORK',
      response.status,
      body.message || 'Failed to generate Excel export.',
    );
  }

  const blob = await response.blob();
  const objectUrl = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = objectUrl;
  link.download = 'drops-of-hope-2027-donors.xlsx';
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(objectUrl);
}

export async function fetchGoogleSheetsStatus(
  signal?: AbortSignal,
): Promise<GoogleSheetsStatus> {
  const baseUrl = getAdminApiBaseUrl();
  let response: Response;
  try {
    response = await fetch(`${baseUrl}/api/admin/donors/export/google-sheets/status`, {
      method: 'GET',
      credentials: 'include',
      cache: 'no-store',
      referrerPolicy: 'no-referrer',
      headers: { Accept: 'application/json' },
      signal,
    });
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') throw err;
    throw new AdminApiError('NETWORK', 0, 'Unable to check Google Sheets integration status.');
  }

  if (response.status === 401 || response.status === 403) {
    throw new AdminApiError('UNAUTHORIZED', response.status, 'Your admin session has expired.');
  }
  if (!response.ok) {
    const body = await parseErrorResponse(response);
    throw new AdminApiError(
      'NETWORK',
      response.status,
      body.message || 'Failed to inspect Google Sheets status.',
    );
  }
  return (await response.json()) as GoogleSheetsStatus;
}

export async function exportDonorsToGoogleSheets(
  filters: AdminDonorFilterParams,
): Promise<GoogleSheetsExportResult> {
  const baseUrl = getAdminApiBaseUrl();
  const csrf = await fetchCsrfToken();

  let response: Response;
  try {
    response = await fetch(`${baseUrl}/api/admin/donors/export/google-sheets`, {
      method: 'POST',
      credentials: 'include',
      cache: 'no-store',
      referrerPolicy: 'no-referrer',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json',
        ...(csrf.token ? { [csrf.headerName || 'X-XSRF-TOKEN']: csrf.token } : {}),
      },
      body: JSON.stringify({
        search: filters.search?.trim() || null,
        registrationStatus: filters.registrationStatus || null,
        slotStatus: filters.slotStatus || null,
        checkInStatus: filters.checkInStatus || null,
      }),
    });
  } catch {
    throw new AdminApiError('NETWORK', 0, 'Network error while exporting to Google Sheets.');
  }

  if (response.status === 401) {
    throw new AdminApiError('UNAUTHORIZED', response.status, 'Your admin session has expired.');
  }
  if (response.status === 403) {
    const body = await parseErrorResponse(response);
    if (body.code) {
      throw new AdminApiError(
        'FORBIDDEN',
        response.status,
        body.message || 'You do not have permission to export donor records to Google Sheets.',
      );
    }
    throw new AdminApiError('UNAUTHORIZED', response.status, 'Your admin session has expired.');
  }
  if (!response.ok) {
    const body = await parseErrorResponse(response);
    throw new AdminApiError(
      response.status === 429 ? 'RATE_LIMITED' : 'NETWORK',
      response.status,
      body.message || 'Google Sheets export failed.',
    );
  }
  return (await response.json()) as GoogleSheetsExportResult;
}

export async function deleteAdminDonorRegistration(
  registrationId: string,
  password: string,
  acknowledged: boolean,
): Promise<AdminDeleteDonorResult> {
  const baseUrl = getAdminApiBaseUrl();
  const csrf = await fetchCsrfToken();

  let response: Response;
  try {
    response = await fetch(`${baseUrl}/api/admin/donors/${encodeURIComponent(registrationId)}`, {
      method: 'DELETE',
      credentials: 'include',
      cache: 'no-store',
      referrerPolicy: 'no-referrer',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json',
        ...(csrf.token ? { [csrf.headerName || 'X-XSRF-TOKEN']: csrf.token } : {}),
      },
      body: JSON.stringify({
        password,
        acknowledged,
      }),
    });
  } catch {
    throw new AdminDeleteDonorError(
      'NETWORK',
      0,
      'Network error while confirming donor registration deletion.',
    );
  }

  if (response.status === 401) {
    throw new AdminApiError('UNAUTHORIZED', response.status, 'Your admin session has expired.');
  }

  if (!response.ok) {
    const body = await parseErrorResponse(response);
    if (response.status === 403 && body.code !== 'PASSWORD_VERIFICATION_FAILED') {
      throw new AdminApiError('UNAUTHORIZED', response.status, 'Your admin session has expired.');
    }
    const retryAfterHeader = response.headers.get('Retry-After');
    const parsedRetry = retryAfterHeader ? Number.parseInt(retryAfterHeader, 10) : NaN;
    throw new AdminDeleteDonorError(
      body.code || 'DELETE_FAILED',
      response.status,
      body.message || 'Unable to delete donor registration.',
      Number.isFinite(parsedRetry) ? parsedRetry : null,
    );
  }

  return (await response.json()) as AdminDeleteDonorResult;
}
