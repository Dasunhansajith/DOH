import type { TicketVerificationApiResponse } from '@/features/donor-pass/ticketApi';

export type TicketVisualTone = 'emerald' | 'amber' | 'teal' | 'crimson' | 'slate';

export interface TicketVisualPresentation {
  tone: TicketVisualTone;
  statusPill: string;
  headline: string;
  sublabel: string;
  registrationLabel: string;
  eventDateDisplay: string;
  venueDisplay: string;
  slotTitleDisplay: string;
  slotDetailDisplay: string | null;
}

const REGISTRATION_STATUS_LABELS: Record<string, string> = {
  CONFIRMED: 'Confirmed',
  PENDING_SLOT: 'Pending Time Slot',
  WAITLISTED: 'Waitlisted',
  CANCELLED: 'Cancelled',
  CHECKED_IN: 'Checked In',
  DELETED: 'Cancelled',
};

export function formatEventDate(
  eventDate: string | null,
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
      weekday: 'short',
      year: 'numeric',
      month: 'long',
      day: 'numeric',
      timeZone: timeZone || 'Asia/Colombo',
    }).format(parsed);
  } catch {
    return eventDate;
  }
}

export function formatAssignedTimeSlot(
  slot: TicketVerificationApiResponse['assignedTimeSlot'],
  timeZone = 'Asia/Colombo',
): { title: string; detail: string | null } {
  if (!slot) {
    return { title: 'Pending Assignment', detail: null };
  }

  const start = new Date(slot.startTime);
  const end = new Date(slot.endTime);
  const zone = timeZone || 'Asia/Colombo';
  const timeRange =
    Number.isNaN(start.getTime()) || Number.isNaN(end.getTime())
      ? null
      : `${new Intl.DateTimeFormat('en-US', {
          hour: 'numeric',
          minute: '2-digit',
          timeZone: zone,
        }).format(start)} – ${new Intl.DateTimeFormat('en-US', {
          hour: 'numeric',
          minute: '2-digit',
          timeZone: zone,
        }).format(end)} (IST)`;

  if (slot.slotLabel) {
    return {
      title: slot.slotLabel,
      detail: timeRange,
    };
  }

  return {
    title: timeRange || 'Assigned Window',
    detail: null,
  };
}

export function buildTicketPresentation(
  ticket: TicketVerificationApiResponse,
): TicketVisualPresentation {
  const registrationLabel =
    REGISTRATION_STATUS_LABELS[ticket.registrationStatus] ?? ticket.registrationStatus;
  const zone = ticket.timeZone || 'Asia/Colombo';
  const eventDateDisplay = formatEventDate(ticket.eventDate, zone);
  const venueDisplay = ticket.venue?.trim()
    ? ticket.venueAddress && ticket.venueAddress.trim() !== ticket.venue.trim()
      ? `${ticket.venue.trim()} — ${ticket.venueAddress.trim()}`
      : ticket.venue.trim()
    : 'To Be Announced';
  const slotFormatted = formatAssignedTimeSlot(ticket.assignedTimeSlot, zone);

  if (ticket.ticketStatus === 'CANCELLED') {
    return {
      tone: 'crimson',
      statusPill: 'CANCELLED',
      headline: 'Ticket Invalidated',
      sublabel: 'This digital pass has been revoked or its registration was cancelled.',
      registrationLabel,
      eventDateDisplay,
      venueDisplay,
      slotTitleDisplay: 'Not Applicable',
      slotDetailDisplay: null,
    };
  }

  if (ticket.ticketStatus === 'EXPIRED') {
    return {
      tone: 'slate',
      statusPill: 'EXPIRED',
      headline: 'Ticket Expired',
      sublabel: 'The validity window for this donor pass has elapsed.',
      registrationLabel,
      eventDateDisplay,
      venueDisplay,
      slotTitleDisplay: slotFormatted.title,
      slotDetailDisplay: slotFormatted.detail,
    };
  }

  if (ticket.ticketStatus === 'CHECKED_IN') {
    return {
      tone: 'teal',
      statusPill: 'CHECKED IN',
      headline: 'Already Checked In',
      sublabel: 'This pass has already been redeemed at donor check-in.',
      registrationLabel,
      eventDateDisplay,
      venueDisplay,
      slotTitleDisplay: slotFormatted.title,
      slotDetailDisplay: slotFormatted.detail,
    };
  }

  if (
    ticket.registrationStatus === 'PENDING_SLOT' ||
    ticket.registrationStatus === 'WAITLISTED'
  ) {
    return {
      tone: 'amber',
      statusPill: ticket.registrationStatus === 'WAITLISTED' ? 'WAITLISTED' : 'PENDING SLOT',
      headline:
        ticket.registrationStatus === 'WAITLISTED'
          ? 'Pass Issued · Waitlisted'
          : 'Pass Issued · Slot Pending',
      sublabel:
        'Genuine registered pass — donation time slot assignment will be announced separately.',
      registrationLabel,
      eventDateDisplay,
      venueDisplay,
      slotTitleDisplay: 'Pending Assignment',
      slotDetailDisplay: null,
    };
  }

  return {
    tone: 'emerald',
    statusPill: 'VALID PASS',
    headline: 'Verified Donor Pass',
    sublabel: 'Authentic Drops of Hope 2027 pass ready for campaign day.',
    registrationLabel,
    eventDateDisplay,
    venueDisplay,
    slotTitleDisplay: slotFormatted.title,
    slotDetailDisplay: slotFormatted.detail,
  };
}
