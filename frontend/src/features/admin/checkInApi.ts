import {
  AdminApiError,
  fetchCsrfToken,
  getAdminApiBaseUrl,
} from '@/features/admin/adminApi';
import type {
  BackendRegistrationStatus,
  BackendTicketStatus,
} from '@/features/registration/registrationApi';

export type CheckInMethod = 'QR_SCAN' | 'MANUAL_ENTRY';

export interface AdminTicketScanVerifyResult {
  registrationId: string;
  ticketId: string;
  registrationReference: string;
  ticketReference: string;
  donorFullName: string;
  registrationStatus: BackendRegistrationStatus;
  ticketStatus: 'VALID' | 'CHECKED_IN' | 'CANCELLED' | 'EXPIRED';
  eventName: string;
  eventDate: string | null;
  venue: string | null;
  timeZone: string | null;
  assignedSlotId: string | null;
  assignedSlotLabel: string | null;
  assignedSlotStartTime: string | null;
  assignedSlotEndTime: string | null;
  eligibleForCheckIn: boolean;
  alreadyCheckedIn: boolean;
  checkedInAt: string | null;
  checkedInByName: string | null;
  checkedInByEmail: string | null;
  checkInMethod: CheckInMethod | null;
  ineligibleReason: string | null;
  statusMessage: string;
}

export interface AdminCheckInConfirmResult {
  checkInId: string;
  registrationId: string;
  ticketId: string;
  registrationReference: string;
  ticketReference: string;
  donorFullName: string;
  registrationStatus: BackendRegistrationStatus;
  ticketStatus: BackendTicketStatus;
  assignedSlotId: string | null;
  assignedSlotLabel: string | null;
  assignedSlotStartTime: string | null;
  assignedSlotEndTime: string | null;
  checkedInAt: string;
  checkedInByName: string | null;
  checkedInByEmail: string;
  checkInMethod: CheckInMethod;
  message: string;
}

export interface CheckInHistoryItem {
  checkInId: string;
  registrationId: string;
  registrationReference: string;
  ticketReference: string;
  donorName: string;
  assignedSlotId: string | null;
  assignedSlotLabel: string | null;
  assignedSlotStartTime: string | null;
  assignedSlotEndTime: string | null;
  checkedInAt: string;
  checkedInByEmail: string;
  checkedInByName: string | null;
  checkInMethod: CheckInMethod;
}

export interface AdminCheckInHistoryPage {
  items: CheckInHistoryItem[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
  totalCheckedInCount: number;
  slotOptions: Array<{ slotId: string; slotLabel: string | null }>;
}

export class CheckInApiError extends AdminApiError {
  readonly serverCode?: string;
  readonly details?: Record<string, string>;

  constructor(
    code: 'UNAUTHORIZED' | 'NETWORK' | 'RATE_LIMITED',
    httpStatus: number,
    message: string,
    serverCode?: string,
    details?: Record<string, string>,
  ) {
    super(code, httpStatus, message);
    this.name = 'CheckInApiError';
    this.serverCode = serverCode;
    this.details = details;
  }
}

async function parseCheckInError(response: Response): Promise<{
  code?: string;
  message?: string;
  fieldErrors?: Record<string, string>;
}> {
  try {
    return (await response.json()) as {
      code?: string;
      message?: string;
      fieldErrors?: Record<string, string>;
    };
  } catch {
    return {};
  }
}

export async function verifyAdminQrTicket(
  qrValue: string,
): Promise<AdminTicketScanVerifyResult> {
  const baseUrl = getAdminApiBaseUrl();
  const csrf = await fetchCsrfToken();

  let response: Response;
  try {
    response = await fetch(`${baseUrl}/api/admin/check-ins/verify`, {
      method: 'POST',
      credentials: 'include',
      cache: 'no-store',
      referrerPolicy: 'no-referrer',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json',
        ...(csrf.token ? { [csrf.headerName || 'X-XSRF-TOKEN']: csrf.token } : {}),
      },
      body: JSON.stringify({ qrValue: qrValue.trim() }),
    });
  } catch {
    throw new CheckInApiError('NETWORK', 0, 'Network error while verifying ticket.');
  }

  if (response.status === 401 || response.status === 403) {
    throw new CheckInApiError('UNAUTHORIZED', response.status, 'Your admin session has expired.');
  }
  if (!response.ok) {
    const err = await parseCheckInError(response);
    throw new CheckInApiError(
      'NETWORK',
      response.status,
      err.message || 'Unable to verify this QR ticket.',
      err.code,
      err.fieldErrors,
    );
  }
  return (await response.json()) as AdminTicketScanVerifyResult;
}

export async function confirmDonorCheckIn(payload: {
  registrationId: string;
  ticketId: string;
  checkInMethod: CheckInMethod;
}): Promise<AdminCheckInConfirmResult> {
  const baseUrl = getAdminApiBaseUrl();
  const csrf = await fetchCsrfToken();

  let response: Response;
  try {
    response = await fetch(`${baseUrl}/api/admin/check-ins/confirm`, {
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
  } catch {
    throw new CheckInApiError('NETWORK', 0, 'Network error while confirming donor check-in.');
  }

  if (response.status === 401 || response.status === 403) {
    throw new CheckInApiError('UNAUTHORIZED', response.status, 'Your admin session has expired.');
  }
  if (!response.ok) {
    const err = await parseCheckInError(response);
    throw new CheckInApiError(
      'NETWORK',
      response.status,
      err.message || 'Check-in failed.',
      err.code,
      err.fieldErrors,
    );
  }
  return (await response.json()) as AdminCheckInConfirmResult;
}

export async function fetchAdminCheckInHistory(
  params: {
    search?: string;
    slotId?: string;
    staff?: string;
    method?: CheckInMethod | '';
    page?: number;
    size?: number;
  },
  signal?: AbortSignal,
): Promise<AdminCheckInHistoryPage> {
  const baseUrl = getAdminApiBaseUrl();
  const query = new URLSearchParams();
  if (params.search?.trim()) query.set('search', params.search.trim());
  if (params.slotId) query.set('slotId', params.slotId);
  if (params.staff?.trim()) query.set('staff', params.staff.trim());
  if (params.method) query.set('method', params.method);
  query.set('page', String(params.page ?? 0));
  query.set('size', String(params.size ?? 15));

  let response: Response;
  try {
    response = await fetch(`${baseUrl}/api/admin/check-ins?${query.toString()}`, {
      method: 'GET',
      credentials: 'include',
      cache: 'no-store',
      referrerPolicy: 'no-referrer',
      headers: { Accept: 'application/json' },
      signal,
    });
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') throw err;
    throw new CheckInApiError('NETWORK', 0, 'Unable to load check-in history.');
  }

  if (response.status === 401 || response.status === 403) {
    throw new CheckInApiError('UNAUTHORIZED', response.status, 'Your admin session has expired.');
  }
  if (!response.ok) {
    const err = await parseCheckInError(response);
    throw new CheckInApiError(
      'NETWORK',
      response.status,
      err.message || 'Failed to load check-in history.',
      err.code,
    );
  }
  return (await response.json()) as AdminCheckInHistoryPage;
}
