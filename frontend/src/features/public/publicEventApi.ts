export interface PublicEventInfo {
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
  registrationOpen: boolean;
  registrationDeadline: string | null;
  registrationCurrentlyOpen: boolean;
  registrationClosedReason: string | null;
  registrationAnnouncement: string | null;
  autoSlotAllocationEnabled: boolean;
  activeSlotCount: number;
  remainingSlotCapacity: number;
  countdownTargetIso: string | null;
}

function resolvePublicApiBaseUrl(): string {
  return (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8081').trim().replace(/\/+$/, '');
}

export async function fetchPublicEventInfo(signal?: AbortSignal): Promise<PublicEventInfo> {
  const baseUrl = resolvePublicApiBaseUrl();
  const response = await fetch(`${baseUrl}/api/public/event`, {
    method: 'GET',
    credentials: 'omit',
    cache: 'no-store',
    referrerPolicy: 'no-referrer',
    headers: { Accept: 'application/json' },
    signal,
  });
  if (!response.ok) {
    throw new Error(`Unable to load campaign schedule (HTTP ${response.status}).`);
  }
  return (await response.json()) as PublicEventInfo;
}

export function formatPublicEventDate(
  eventDate: string | null | undefined,
  timeZone = 'Asia/Colombo',
): string {
  if (!eventDate) {
    return 'To Be Announced';
  }
  const parsed = new Date(`${eventDate}T12:00:00Z`);
  if (Number.isNaN(parsed.getTime())) {
    return eventDate;
  }
  try {
    return new Intl.DateTimeFormat('en-US', {
      weekday: 'long',
      year: 'numeric',
      month: 'long',
      day: 'numeric',
      timeZone: timeZone || 'Asia/Colombo',
    }).format(parsed);
  } catch {
    return eventDate;
  }
}

export function formatLocalTime12h(rawTime: string | null | undefined): string | null {
  if (!rawTime) return null;
  const parts = rawTime.split(':');
  if (parts.length < 2) return rawTime;
  const hour24 = Number.parseInt(parts[0], 10);
  const minute = Number.parseInt(parts[1], 10);
  if (!Number.isFinite(hour24) || !Number.isFinite(minute)) return rawTime;
  const suffix = hour24 >= 12 ? 'PM' : 'AM';
  const hour12 = hour24 % 12 === 0 ? 12 : hour24 % 12;
  return `${hour12}:${String(minute).padStart(2, '0')} ${suffix}`;
}

export function formatPublicTimeWindow(
  startTime: string | null | undefined,
  endTime: string | null | undefined,
): string {
  const start = formatLocalTime12h(startTime);
  const end = formatLocalTime12h(endTime);
  if (start && end) {
    return `${start} – ${end} (IST)`;
  }
  return 'To Be Announced';
}
