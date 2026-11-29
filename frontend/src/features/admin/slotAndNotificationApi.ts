import {
  AdminApiError,
  fetchCsrfToken,
  getAdminApiBaseUrl,
  parseErrorResponse,
} from '@/features/admin/adminApi';
import type { BackendRegistrationStatus } from '@/features/registration/registrationApi';

export type EventScheduleStatus = 'DRAFT' | 'CONFIRMED';
export type NotificationChannel = 'EMAIL' | 'SMS';
export type NotificationDeliveryStatus =
  | 'PENDING'
  | 'QUEUED'
  | 'PROCESSING'
  | 'SENT'
  | 'DELIVERED'
  | 'FAILED'
  | 'DELIVERY_DISABLED';

export interface TimeSlotView {
  slotId: string;
  slotLabel: string | null;
  startTime: string;
  endTime: string;
  capacity: number;
  allocatedCount: number;
  availableSeats: number;
  active: boolean;
  status: 'AVAILABLE' | 'FULL' | 'INACTIVE';
}

export interface AdminTimeSlotOverview {
  editionYear: number;
  eventName: string;
  eventDate: string | null;
  venue: string | null;
  venueAddress: string | null;
  startTime: string | null;
  endTime: string | null;
  timeZone: string;
  slotDurationMinutes: number;
  defaultSlotCapacity: number;
  scheduleStatus: EventScheduleStatus;
  scheduleConfirmedAt: string | null;
  registrationOpen: boolean;
  totalRegisteredDonors: number;
  assignedDonors: number;
  pendingDonors: number;
  waitlistedDonors: number;
  totalCapacity: number;
  totalAllocated: number;
  totalAvailableSeats: number;
  previouslyNotifiedDonors: number;
  donorsNeedingUpdatedNotification: number;
  slots: TimeSlotView[];
}

export interface EventDateChangeImpact {
  previousEventDate: string | null;
  newEventDate: string | null;
  assignedDonorsAffected: number;
  previouslyNotifiedDonors: number;
}

export interface ReassignDonorSlotPayload {
  newSlotId: string;
  reason?: string | null;
}

export interface ReassignDonorSlotResult {
  registrationId: string;
  registrationReference: string;
  fullName: string;
  eventDate: string | null;
  previousSlotId: string | null;
  previousSlotLabel: string | null;
  newSlotId: string;
  newSlotLabel: string | null;
  newSlotStartTime: string;
  newSlotEndTime: string;
  appointmentVersion: number;
  previouslyNotified: boolean;
  reason: string | null;
  reassignedAt: string;
}

export interface SaveSlotConfigDraftPayload {
  eventName: string;
  eventDate: string;
  venue: string;
  venueAddress: string;
  startTime: string;
  endTime: string;
  timeZone: string;
  slotDurationMinutes: number;
  defaultSlotCapacity: number;
}

export interface SlotAssignedDonor {
  registrationId: string;
  registrationReference: string;
  fullName: string;
  email: string;
  phone: string;
  registrationStatus: BackendRegistrationStatus;
  appointmentVersion: number;
  notificationConsent: boolean;
  registeredAt: string;
}

export interface AllocationPreview {
  mode: string;
  scheduleConfirmed: boolean;
  eligibleQueueCount: number;
  projectedAssignedCount: number;
  projectedWaitlistedCount: number;
  totalAvailableSeatsBefore: number;
  slotProjections: Array<{
    slotId: string;
    slotLabel: string;
    capacity: number;
    currentAllocated: number;
    projectedAdditions: number;
    projectedFinalAllocated: number;
  }>;
  sampleDonors: Array<{
    registrationId: string;
    registrationReference: string;
    donorName: string;
    registeredAt: string;
    currentStatus: BackendRegistrationStatus;
    projectedStatus: string;
    projectedSlotLabel: string | null;
  }>;
}

export interface AllocationExecutionResult {
  mode: string;
  processedCount: number;
  assignedCount: number;
  waitlistedCount: number;
  message: string;
}

export interface NotificationProviderStatus {
  emailConfigured: boolean;
  emailProviderName: string;
  emailSenderAddress: string | null;
  smsConfigured: boolean;
  smsProviderName: string;
  smsSenderId: string | null;
}

export interface NotificationPreviewResponse {
  channel: NotificationChannel;
  notificationType: string;
  providerConfigured: boolean;
  providerName: string;
  scheduleStatus: EventScheduleStatus;
  eventDate: string | null;
  venue: string | null;
  venueAddress: string | null;
  timeZone: string | null;
  warningMessage: string | null;
  totalEvaluatedCount: number;
  eligibleCount: number;
  excludedCount: number;
  exclusionBreakdown: Record<string, number>;
  sampleRecipientMasked: string | null;
  sampleSubject: string | null;
  sampleBody: string | null;
  smsCharacterCount: number | null;
  smsSegmentCount: number | null;
  eligibleRecipients: Array<{
    donorId: string;
    registrationReference: string;
    fullName: string;
    maskedContact: string;
    slotLabel: string;
    appointmentVersion: number;
  }>;
  excludedRecipients: Array<{
    donorId: string;
    registrationReference: string;
    fullName: string;
    reasonCode: string;
    reasonMessage: string;
  }>;
}

export interface NotificationSendResponse {
  channel: NotificationChannel;
  providerName: string;
  providerConfigured: boolean;
  queuedCount: number;
  skippedCount: number;
  skippedBreakdown: Record<string, number>;
  queuedJobIds: string[];
}

export interface NotificationHistoryItem {
  jobId: string;
  donorId: string;
  registrationReference: string;
  donorName: string;
  channel: NotificationChannel;
  notificationType: string;
  status: NotificationDeliveryStatus;
  maskedRecipient: string;
  appointmentVersion: number | null;
  providerName: string | null;
  providerStatus: string | null;
  retryCount: number;
  createdAt: string;
  sentAt: string | null;
  deliveredAt: string | null;
  lastError: string | null;
}

async function adminRequest<T>(
  path: string,
  options: {
    method: 'GET' | 'POST' | 'PUT' | 'PATCH';
    body?: unknown;
    signal?: AbortSignal;
    defaultError: string;
  },
): Promise<T> {
  const baseUrl = getAdminApiBaseUrl();
  const headers: Record<string, string> = { Accept: 'application/json' };
  if (options.method !== 'GET') {
    const csrf = await fetchCsrfToken();
    headers['Content-Type'] = 'application/json';
    if (csrf.token) {
      headers[csrf.headerName || 'X-XSRF-TOKEN'] = csrf.token;
    }
  }

  let response: Response;
  try {
    response = await fetch(`${baseUrl}${path}`, {
      method: options.method,
      credentials: 'include',
      cache: 'no-store',
      referrerPolicy: 'no-referrer',
      headers,
      body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
      signal: options.signal,
    });
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') throw err;
    throw new AdminApiError('NETWORK', 0, options.defaultError);
  }

  if (response.status === 401 || response.status === 403) {
    throw new AdminApiError(
      'UNAUTHORIZED',
      response.status,
      'Your admin session has expired. Please sign in again.',
    );
  }
  if (!response.ok) {
    const body = await parseErrorResponse(response);
    throw new AdminApiError('NETWORK', response.status, body.message || options.defaultError);
  }
  return (await response.json()) as T;
}

export const fetchTimeSlotOverview = (signal?: AbortSignal) =>
  adminRequest<AdminTimeSlotOverview>('/api/admin/slots/overview', {
    method: 'GET',
    signal,
    defaultError: 'Failed to load event configuration and time slots.',
  });

export const previewEventDateChangeImpact = (newDate: string, signal?: AbortSignal) =>
  adminRequest<EventDateChangeImpact>(
    `/api/admin/slots/config/date-change-impact?newDate=${encodeURIComponent(newDate)}`,
    {
      method: 'GET',
      signal,
      defaultError: 'Failed to inspect event date change impact.',
    },
  );

export const reassignDonorTimeSlot = (
  registrationId: string,
  payload: ReassignDonorSlotPayload,
) =>
  adminRequest<ReassignDonorSlotResult>(
    `/api/admin/donors/${encodeURIComponent(registrationId)}/time-slot`,
    {
      method: 'PATCH',
      body: {
        newSlotId: payload.newSlotId,
        reason: payload.reason?.trim() || null,
      },
      defaultError: 'Failed to reassign donor time slot.',
    },
  );

export const saveSlotConfigDraft = (payload: SaveSlotConfigDraftPayload) =>
  adminRequest<AdminTimeSlotOverview>('/api/admin/slots/config/draft', {
    method: 'PUT',
    body: payload,
    defaultError: 'Failed to save schedule draft.',
  });

export const generateTimeSlots = () =>
  adminRequest<AdminTimeSlotOverview>('/api/admin/slots/generate', {
    method: 'POST',
    defaultError: 'Failed to generate consecutive 30-minute time slots.',
  });

export const confirmEventSchedule = () =>
  adminRequest<AdminTimeSlotOverview>('/api/admin/slots/confirm', {
    method: 'POST',
    defaultError: 'Failed to confirm the event schedule.',
  });

export const updateSlotCapacity = (slotId: string, capacity: number) =>
  adminRequest<TimeSlotView>(`/api/admin/slots/${encodeURIComponent(slotId)}/capacity`, {
    method: 'PATCH',
    body: { capacity, active: null },
    defaultError: 'Failed to update slot capacity.',
  });

export const fetchSlotAssignedDonors = (slotId: string, signal?: AbortSignal) =>
  adminRequest<SlotAssignedDonor[]>(`/api/admin/slots/${encodeURIComponent(slotId)}/donors`, {
    method: 'GET',
    signal,
    defaultError: 'Failed to load donors assigned to this slot.',
  });

export const previewBatchAllocation = (mode: 'pending' | 'waitlist') =>
  adminRequest<AllocationPreview>(`/api/admin/slots/allocations/${mode}/preview`, {
    method: 'GET',
    defaultError: `Failed to preview ${mode} allocation.`,
  });

export const executeBatchAllocation = (mode: 'pending' | 'waitlist') =>
  adminRequest<AllocationExecutionResult>(`/api/admin/slots/allocations/${mode}/confirm`, {
    method: 'POST',
    defaultError: `Failed to execute ${mode} allocation.`,
  });

export const fetchNotificationProviderStatus = (signal?: AbortSignal) =>
  adminRequest<NotificationProviderStatus>('/api/admin/notifications/providers/status', {
    method: 'GET',
    signal,
    defaultError: 'Failed to load notification provider status.',
  });

export const previewNotificationDispatch = (
  channel: NotificationChannel,
  donorIds?: string[],
  includeAlreadyNotified = false,
) =>
  adminRequest<NotificationPreviewResponse>('/api/admin/notifications/preview', {
    method: 'POST',
    body: {
      channel,
      donorIds: donorIds && donorIds.length > 0 ? donorIds : null,
      includeAlreadyNotified,
    },
    defaultError: `Failed to generate ${channel} notification preview.`,
  });

export const sendNotificationDispatch = (
  channel: NotificationChannel,
  donorIds?: string[],
  forceResend = false,
) =>
  adminRequest<NotificationSendResponse>('/api/admin/notifications/send', {
    method: 'POST',
    body: {
      channel,
      donorIds: donorIds && donorIds.length > 0 ? donorIds : null,
      forceResend,
    },
    defaultError: `Failed to queue ${channel} notifications.`,
  });

export const fetchNotificationHistory = (
  channel?: NotificationChannel,
  signal?: AbortSignal,
) =>
  adminRequest<{ items: NotificationHistoryItem[] }>(
    channel ? `/api/admin/notifications/history?channel=${channel}` : '/api/admin/notifications/history',
    {
      method: 'GET',
      signal,
      defaultError: 'Failed to load notification delivery history.',
    },
  );
