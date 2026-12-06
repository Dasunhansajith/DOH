import type {
  AssignedTimeSlotSummary,
  BackendRegistrationStatus,
} from '@/features/registration/registrationApi';

export type VerifiedTicketStatus = 'VALID' | 'CHECKED_IN' | 'CANCELLED' | 'EXPIRED';

export interface TicketVerificationApiResponse {
  ticketReference: string;
  ticketStatus: VerifiedTicketStatus;
  registrationStatus: BackendRegistrationStatus;
  eventName: string;
  eventDate: string | null;
  venue: string | null;
  venueAddress?: string | null;
  timeZone?: string | null;
  assignedTimeSlot: AssignedTimeSlotSummary | null;
  message: string;
}

export type TicketVerificationErrorKind = 'INVALID' | 'EXPIRED_OR_USED' | 'RATE_LIMITED' | 'NETWORK';

export interface TicketRedemptionApiResponse extends TicketVerificationApiResponse {
  qrCodeDataUrl: string | null;
}

export class TicketVerificationError extends Error {
  readonly kind: TicketVerificationErrorKind;
  readonly retryAfterSeconds: number | null;

  constructor(
    kind: TicketVerificationErrorKind,
    message: string,
    retryAfterSeconds: number | null = null,
  ) {
    super(message);
    this.name = 'TicketVerificationError';
    this.kind = kind;
    this.retryAfterSeconds = retryAfterSeconds;
  }
}

function isLoopbackHost(hostname: string): boolean {
  return hostname === 'localhost' || hostname === '127.0.0.1' || hostname === '[::1]';
}

export function resolveSecureTicketApiBaseUrl(): string {
  const configured = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8081')
    .trim()
    .replace(/\/+$/, '');

  const parsed = new URL(
    configured,
    typeof window !== 'undefined' ? window.location.origin : 'https://localhost',
  );

  if (import.meta.env.PROD && parsed.protocol !== 'https:' && !isLoopbackHost(parsed.hostname)) {
    throw new TicketVerificationError(
      'NETWORK',
      'Secure HTTPS transport is required for ticket verification in production.',
    );
  }

  return parsed.toString().replace(/\/+$/, '');
}

export async function verifyDonorTicket(
  token: string,
  signal?: AbortSignal,
): Promise<TicketVerificationApiResponse> {
  const baseUrl = resolveSecureTicketApiBaseUrl();

  let response: Response;
  try {
    response = await fetch(`${baseUrl}/api/tickets/verify`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json',
      },
      body: JSON.stringify({ token }),
      credentials: 'omit',
      cache: 'no-store',
      referrerPolicy: 'no-referrer',
      signal,
    });
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') {
      throw error;
    }
    throw new TicketVerificationError(
      'NETWORK',
      'We could not reach the verification service right now. Please check your connection and try again.',
    );
  }

  if (response.status === 429) {
    const retryAfterHeader = response.headers.get('Retry-After');
    const retrySeconds = retryAfterHeader ? Number.parseInt(retryAfterHeader, 10) : Number.NaN;
    throw new TicketVerificationError(
      'RATE_LIMITED',
      'Too many verification attempts. Please wait a moment before scanning again.',
      Number.isFinite(retrySeconds) ? retrySeconds : null,
    );
  }

  let body: Partial<TicketVerificationApiResponse> & { message?: string } = {};
  try {
    body = (await response.json()) as Partial<TicketVerificationApiResponse> & { message?: string };
  } catch {
    // Handle empty/non-JSON responses gracefully below
  }

  if (!response.ok) {
    if (response.status === 400 || response.status === 404) {
      throw new TicketVerificationError(
        'INVALID',
        body.message ||
          'This QR ticket could not be verified. Please scan the original QR pass or contact event organizers.',
      );
    }
    throw new TicketVerificationError(
      'NETWORK',
      body.message || 'Verification service is temporarily unavailable. Please try again shortly.',
    );
  }

  if (
    !body.ticketReference ||
    !body.ticketStatus ||
    !body.registrationStatus ||
    !body.eventName ||
    !body.message
  ) {
    throw new TicketVerificationError(
      'NETWORK',
      'Received an incomplete verification response from the server.',
    );
  }

  return body as TicketVerificationApiResponse;
}

export async function redeemEmailQrTicket(
  code: string,
  email: string,
  signal?: AbortSignal,
): Promise<TicketRedemptionApiResponse> {
  const baseUrl = resolveSecureTicketApiBaseUrl();

  let response: Response;
  try {
    response = await fetch(`${baseUrl}/api/tickets/redeem`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json',
      },
      body: JSON.stringify({ code, email }),
      credentials: 'omit',
      cache: 'no-store',
      referrerPolicy: 'no-referrer',
      signal,
    });
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') {
      throw error;
    }
    throw new TicketVerificationError(
      'NETWORK',
      'We could not reach the pass service right now. Please check your connection and try again.',
    );
  }

  if (response.status === 429) {
    const retryAfterHeader = response.headers.get('Retry-After');
    const retrySeconds = retryAfterHeader ? Number.parseInt(retryAfterHeader, 10) : Number.NaN;
    throw new TicketVerificationError(
      'RATE_LIMITED',
      'Too many attempts. Please wait a moment before trying again.',
      Number.isFinite(retrySeconds) ? retrySeconds : null,
    );
  }

  let body: Partial<TicketRedemptionApiResponse> & { message?: string } = {};
  try {
    body = (await response.json()) as Partial<TicketRedemptionApiResponse> & { message?: string };
  } catch {
    // Handle empty/non-JSON responses gracefully below
  }

  if (!response.ok) {
    if (response.status === 410) {
      throw new TicketVerificationError(
        'EXPIRED_OR_USED',
        body.message ||
          'This one-time QR ticket link has expired, been locked, or has already been redeemed.',
      );
    }
    if (response.status === 400 || response.status === 404) {
      throw new TicketVerificationError(
        'INVALID',
        body.message ||
          'This QR ticket link could not be verified. Please verify your registered email address.',
      );
    }
    throw new TicketVerificationError(
      'NETWORK',
      body.message || 'Pass redemption is temporarily unavailable. Please try again shortly.',
    );
  }

  if (
    !body.ticketReference ||
    !body.ticketStatus ||
    !body.registrationStatus ||
    !body.eventName ||
    !body.message
  ) {
    throw new TicketVerificationError(
      'NETWORK',
      'Received an incomplete pass response from the server.',
    );
  }

  return body as TicketRedemptionApiResponse;
}
